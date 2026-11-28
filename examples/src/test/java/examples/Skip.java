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
package examples;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import examples.CalcSource.CalcVariant;
import org.atpfivt.elara.api.SkipMarker;

/**
 * This project's type-safe skip annotation: {@code @Skip(BUGGY)} or {@code @Skip(value = BUGGY, description = "...")}
 * on a comparison test method. Elara finds it through {@link SkipMarker} and reads {@code value()} and
 * {@code description()} by convention. The nested container lets the annotation repeat, one description per variant;
 * an array {@code value()} would allow several constants in one annotation instead. The library's own
 * {@link org.atpfivt.elara.api.Skip} does the same by constant name without a project annotation.
 */
@SkipMarker
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Repeatable(Skip.List.class)
public @interface Skip {

    /** The variants to skip. */
    CalcVariant value();

    /** Reported as the skip reason; an empty description reports "skipped by @Skip". */
    String description() default "";

    /** Holds repeated {@code @Skip} annotations; the compiler writes it, not the test author. */
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @interface List {
        Skip[] value();
    }
}
