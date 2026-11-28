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
package verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import examples.Calc;
import examples.CalcSource;
import examples.CalcSource.CalcVariant;
import org.atpfivt.elara.api.ComparisonTest;
import org.atpfivt.elara.api.Skip;
import org.atpfivt.elara.api.SkipMarker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Violations of the {@link SkipMarker} contract invalidate the method and report why; the other methods run. */
class SkipContractTest {

    @Test
    void contractViolationsAreReportedOnTheMethod() {
        Run run = Run.of(selectClass(Violations.class));
        String tree = run.tree(Violations.class.getName());
        assertThat(run.leaves()).as(tree).containsExactly("Violations > oddDescription(Calc) > Good");
        assertThat(tree)
                .contains(
                    "integer(Calc) ↷ @SkipInt.value() must return the variant enum constants or their names,"
                        + " not Integer",
                    "integers(Calc) ↷ @SkipInts.value() must return the variant enum constants or their names,"
                        + " not int[]",
                    "noValue(Calc) ↷ @SkipNothing must declare value() with the variants to skip",
                    "twice(Calc) ↷ @Skip skips BUGGY twice",
                    "twiceInOneArray(Calc) ↷ @SkipArray skips BUGGY twice",
                    "Buggy ↷ skipped by @SkipOddDescription")
                .doesNotContain("✘");
        assertThat(run.violations).isEmpty();
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Violations")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class Violations {

        @Test
        @SkipInt(1)
        void integer(Calc calc) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }

        @Test
        @SkipInts({1, 2})
        void integers(Calc calc) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }

        @Test
        @SkipNothing
        void noValue(Calc calc) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }

        @Test
        @Skip("BUGGY")
        @Skip("BUGGY")
        void twice(Calc calc) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }

        @Test
        @SkipArray({CalcVariant.BUGGY, CalcVariant.BUGGY})
        void twiceInOneArray(Calc calc) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }

        /** A {@code description()} of another type is not the reason: the reason names the annotation. */
        @Test
        @SkipOddDescription(CalcVariant.BUGGY)
        void oddDescription(Calc calc) {
            assertThat(calc).isExactlyInstanceOf(Calc.Good.class);
        }
    }

    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipInt {
        int value();
    }

    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipInts {
        int[] value();
    }

    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipNothing {
    }

    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipArray {
        CalcVariant[] value();
    }

    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipOddDescription {
        CalcVariant value();

        int description() default 0;
    }
}
