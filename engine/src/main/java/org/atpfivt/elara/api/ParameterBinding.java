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
package org.atpfivt.elara.api;

import static org.apiguardian.api.API.Status.EXPERIMENTAL;

import java.util.Objects;
import java.util.function.BiFunction;

import org.apiguardian.api.API;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Supplies a comparison parameter of an exact class for the current variant.
 *
 * @param <V> the enum of the comparison variants
 * @param <T> the parameter type
 * @param type the class matched against the declared parameter type
 * @param resolver the function invoked by Jupiter with the context and the current variant
 * @see ComparisonSource#parameterBindings()
 */
@API(status = EXPERIMENTAL, since = "1.3.0")
public record ParameterBinding<V extends Enum<V> & Variant, T>(
        Class<T> type, BiFunction<ExtensionContext, V, @Nullable T> resolver) {

    /**
     * Creates a binding with a type and resolver function.
     *
     * @param type the class matched against the declared parameter type
     * @param resolver the function that supplies the value during a test invocation
     */
    public ParameterBinding {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(resolver, "resolver");
    }

    /**
     * Binds an exact parameter class to a function for the current variant.
     *
     * @param <V> the enum of the comparison variants
     * @param <T> the parameter type
     * @param type the class matched against the declared parameter type
     * @param resolver the function that supplies the value during a test invocation
     * @return the binding
     */
    public static <V extends Enum<V> & Variant, T> ParameterBinding<V, T> of(
            Class<T> type, BiFunction<ExtensionContext, V, @Nullable T> resolver) {
        return new ParameterBinding<>(type, resolver);
    }
}
