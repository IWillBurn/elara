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

import org.apiguardian.api.API;
import org.jspecify.annotations.NullUnmarked;

/**
 * An enum constant representing a comparison variant. A comparison test receives the current constant through a
 * parameter typed as the enum, as {@code Variant}, or as any interface between the two that the enum implements.
 */
@API(status = EXPERIMENTAL, since = "0.1")
public interface Variant {

    /**
     * The constant name identifies the variant in test selectors; {@link SkipMarker} annotations name the constant
     * itself.
     *
     * @return the name of the enum constant
     */
    @NullUnmarked
    String name();

    /**
     * The label shown in the test tree.
     *
     * @return the display name of the variant, by default its constant name
     */
    default String testName() {
        return name();
    }

    /**
     * Whether this variant is a reference implementation.
     *
     * @return {@code true} for an oracle, {@code false} by default
     */
    default boolean isOracle() {
        return false;
    }
}
