/*
 * Copyright 2026 Elara contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.atpfivt.elara.engine;

import static java.util.stream.Collectors.toUnmodifiableMap;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.atpfivt.elara.api.ComparisonSource;
import org.atpfivt.elara.api.ParameterBinding;
import org.atpfivt.elara.api.Variant;
import org.atpfivt.elara.engine.ComparisonClass.Implementation;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;

/** Supplies the current enum constant and the arguments of that variant to Jupiter. */
record VariantParameterResolver<V extends Enum<V> & Variant>(Map<String, V> variants, ComparisonSource<V> source,
        List<ParameterBinding<V, ?>> bindings)
        implements ParameterResolver {

    private static final Namespace NAMESPACE = Namespace.create(VariantParameterResolver.class);

    private record Resolvers(List<ParameterResolver> entries) {
    }

    private record SelectedResolver(ParameterResolver delegate) {
    }

    private record BindingResolver<V extends Enum<V> & Variant>(ParameterBinding<V, ?> binding, V variant)
            implements ParameterResolver {

        @Override
        public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
            return parameter.getParameter().getType() == binding.type();
        }

        @Override
        public @Nullable Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
            return binding.resolver().apply(context, variant);
        }
    }

    VariantParameterResolver(List<Implementation> implementations, ComparisonSource<V> source) {
        this(implementations.stream().collect(toUnmodifiableMap(Implementation::name,
            implementation -> source.variantType().cast(implementation.variant()))),
            source, List.copyOf(source.parameterBindings()));
    }

    @Override
    public ExtensionContextScope getTestInstantiationExtensionContextScope(ExtensionContext context) {
        return ExtensionContextScope.TEST_METHOD;
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        var leaf = context.getTestMethod().orElse(null);
        if (leaf == null || !leaf.isAnnotationPresent(ImplementationLeaf.class)) {
            return false;
        }
        var executable = parameter.getDeclaringExecutable();
        if (executable instanceof Constructor<?> && executable.getDeclaringClass() == leaf.getDeclaringClass()) {
            return false; // The generated nested constructor takes Jupiter's argument set.
        }
        var marker = leaf.getAnnotation(ImplementationLeaf.class);
        return isVariantParameter(parameter.getParameter().getType(), marker.variantType())
                || selectResolver(parameter, context, marker.value());
    }

    @Override
    public @Nullable Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        var marker = Objects.requireNonNull(context.getRequiredTestMethod().getAnnotation(ImplementationLeaf.class));
        if (isVariantParameter(parameter.getParameter().getType(), marker.variantType())) {
            return variants.get(marker.value());
        }
        var selected = context.getStore(NAMESPACE).remove(parameter.getParameter(), SelectedResolver.class);
        if (selected == null) {
            throw new ParameterResolutionException("No resolver for " + parameter.getParameter());
        }
        return selected.delegate().resolveParameter(parameter, context);
    }

    /** The enum itself, {@link Variant}, or an interface between them that the enum implements. */
    static boolean isVariantParameter(Class<?> type, Class<? extends Variant> variantType) {
        return type == variantType || Variant.class.isAssignableFrom(type) && type.isAssignableFrom(variantType);
    }

    private boolean selectResolver(ParameterContext parameter, ExtensionContext context, String name) {
        var store = context.getStore(NAMESPACE);
        var resolvers = store.computeIfAbsent(name,
            key -> resolversFor(Objects.requireNonNull(variants.get(key))), Resolvers.class);
        ParameterResolver match = null;
        for (var resolver : resolvers.entries()) {
            if (resolver.supportsParameter(parameter, context)) {
                if (match != null) {
                    throw new ParameterResolutionException("Multiple resolvers for " + parameter.getParameter()
                            + " on comparison variant " + name + ": " + match + ", " + resolver);
                }
                match = resolver;
            }
        }
        if (match == null) {
            return false;
        }
        store.put(parameter.getParameter(), new SelectedResolver(match));
        return true;
    }

    private Resolvers resolversFor(V variant) {
        List<ParameterResolver> resolvers = source.parameterResolvers(variant);
        if (bindings.isEmpty()) {
            return new Resolvers(List.copyOf(resolvers));
        }
        List<ParameterResolver> combined = new ArrayList<>(resolvers.size() + bindings.size());
        combined.addAll(resolvers);
        for (var binding : bindings) {
            combined.add(new BindingResolver<>(binding, variant));
        }
        return new Resolvers(List.copyOf(combined));
    }
}
