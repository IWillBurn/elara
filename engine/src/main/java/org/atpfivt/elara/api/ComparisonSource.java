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

import java.util.List;

import org.apiguardian.api.API;
import org.junit.jupiter.api.extension.Extension;
import org.junit.jupiter.api.extension.ParameterResolver;

/**
 * Selects enum variants and supplies Jupiter extensions for their comparison tests.
 *
 * @param <V> the enum of the comparison variants
 */
@API(status = EXPERIMENTAL, since = "0.1")
public interface ComparisonSource<V extends Enum<V> & Variant> extends Extension {

    /**
     * The enum of the comparison variants.
     *
     * @return the variant enum class
     */
    Class<V> variantType();

    /**
     * Lists active variants in discovery order. Keep construction and this method free of resource startup.
     *
     * @return the variants to run, by default all constants of the enum
     */
    default List<V> variants() {
        return List.of(variantType().getEnumConstants());
    }

    /**
     * Declares the parameter classes and how to obtain their values on every variant.
     * Elara reads the bindings during discovery and again for the source instance that runs the tests.
     * This method must be safe to call before any lifecycle callbacks. The resolver functions run on demand
     * during test execution.
     *
     * @return the typed bindings, empty by default
     */
    default List<ParameterBinding<V, ?>> parameterBindings() {
        return List.of();
    }

    /**
     * Supplies additional Jupiter resolvers on demand for a test invocation of the given variant.
     * Elara also resolves the variant enum itself.
     *
     * @param variant the variant of the test invocation
     * @return the resolvers of the implementation parameters of that variant
     */
    default List<ParameterResolver> parameterResolvers(V variant) {
        return List.of();
    }
}
