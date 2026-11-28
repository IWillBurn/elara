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

import java.util.Arrays;
import java.util.Optional;

import org.apiguardian.api.API;
import org.atpfivt.elara.engine.ImplementationLeaf;
import org.junit.jupiter.api.extension.ExtensionConfigurationException;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;

/** Access to the variant and the owning class from a Jupiter extension. */
@API(status = EXPERIMENTAL, since = "0.1")
public final class ComparisonContext {

    private ComparisonContext() {
    }

    /**
     * The active enum variant, if this context represents one comparison invocation.
     *
     * @param context the extension context of a test, a test invocation, or one of its resolvers
     * @return the variant of the current implementation leaf, or empty outside a comparison invocation
     */
    public static Optional<Variant> variant(ExtensionContext context) {
        return context.getTestMethod().map(method -> method.getAnnotation(ImplementationLeaf.class))
                .flatMap(leaf -> Arrays.stream(leaf.variantType().getEnumConstants())
                        .filter(variant -> variant.name().equals(leaf.value())).findFirst());
    }

    /**
     * The comparison class context, or its current class-template invocation when applicable.
     *
     * @param context the extension context of the comparison class, one of its tests, or one of their resolvers
     * @return the nearest enclosing context of the comparison class
     * @throws ExtensionConfigurationException when no enclosing context belongs to a comparison class
     */
    public static ExtensionContext classContext(ExtensionContext context) {
        var current = Optional.of(context);
        while (current.isPresent()) {
            ExtensionContext candidate = current.orElseThrow();
            if (candidate.getTestMethod().isEmpty() && candidate.getTestClass()
                    .filter(type -> AnnotationSupport.isAnnotated(type, ComparisonTest.class)).isPresent()) {
                return candidate;
            }
            current = candidate.getParent();
        }
        throw new ExtensionConfigurationException("No comparison class context for " + context.getUniqueId());
    }
}
