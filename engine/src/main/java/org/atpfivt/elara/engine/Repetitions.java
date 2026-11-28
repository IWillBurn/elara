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

import static org.apiguardian.api.API.Status.INTERNAL;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.apiguardian.api.API;
import org.junit.jupiter.api.ClassTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * The generated counterpart of a user's {@link org.junit.jupiter.api.RepeatedTest}: makes the generated class of the
 * method a Jupiter class template with one invocation per repetition, so that every repetition holds one test per
 * implementation.
 */
@API(status = INTERNAL, since = "0.1")
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ClassTemplate
@ExtendWith(RepetitionProvider.class)
public @interface Repetitions {

    /**
     * The number of repetitions.
     *
     * @return {@code RepeatedTest.value()} of the user's method
     */
    int value();

    /**
     * The display name pattern of a repetition.
     *
     * @return {@code RepeatedTest.name()} of the user's method
     */
    String name();

    /**
     * The number of failures of one implementation after which its remaining repetitions are skipped.
     *
     * @return {@code RepeatedTest.failureThreshold()} of the user's method
     */
    int failureThreshold();
}
