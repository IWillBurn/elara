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

/** Selects enum variants and supplies Jupiter extensions for their comparison tests. */
@API(status = EXPERIMENTAL, since = "0.1")
public interface ComparisonSource<V extends Enum<V> & Variant> extends Extension {

    Class<V> variantType();

    /** Lists active variants in discovery order. Keep construction and this method free of resource startup. */
    default List<V> variants() {
        return List.of(variantType().getEnumConstants());
    }

    /** Supplies the parameter resolvers for one test invocation. Elara also resolves the variant enum itself. */
    List<ParameterResolver> parameterResolvers(V variant);
}
