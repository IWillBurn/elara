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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.apiguardian.api.API;

/**
 * Runs every {@code @Test} and {@code @ParameterizedTest} method of the annotated class on each variant.
 * The {@linkplain #value() source} selects enum variants, supplies parameter resolvers, and may implement Jupiter
 * lifecycle callbacks. The current enum constant is also available as a test parameter. For parameterized methods,
 * Elara infers the argument-set prefix from typed {@linkplain ComparisonSource#parameterBindings() bindings}.
 * Use {@link ComparisonArguments} to specify the prefix explicitly.
 * Each variant becomes a separate leaf under the method (or under the argument set).
 *
 * <p>Use this as a meta-annotation on a runtime-retained annotation to reuse a source across test classes.
 *
 * <p>The annotation has no Jupiter meta-annotations: such classes are run by the Elara,
 * which generates a carrier class at run time and lets the real Jupiter execute it. The ordinary Jupiter engine does
 * not run them.
 */
@API(status = EXPERIMENTAL, since = "0.1")
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface ComparisonTest {

    /**
     * A source with a no-arg constructor that declares variants and may provide Jupiter extensions.
     *
     * @return the source class
     */
    Class<? extends ComparisonSource<?>> value();
}
