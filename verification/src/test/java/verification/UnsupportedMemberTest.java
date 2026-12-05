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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;

import java.util.stream.Stream;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.commons.JUnitException;
import org.junit.platform.launcher.TestIdentifier;

/** Members Elara cannot run are leaves skipped with the reason; the valid methods of the class still run. */
class UnsupportedMemberTest {

    private static final String CLASS_ID = "[engine:elara]/[class:" + Members.class.getName() + "]";

    @Test
    void unsupportedMembersAreSkippedWithTheReason() {
        Run run = Run.of(selectClass(Members.class));
        String tree = run.tree(Members.class.getName());
        assertThat(run.leaves()).as(tree).containsExactly("Members > valid(Calc) > Good",
            "Members > valid(Calc) > Buggy");
        String invalidShape = "a test method must not be static or private and must return void";
        String count = "declare @ComparisonArguments with the number of leading arguments supplied by the"
                + " parameterized source";
        assertThat(tree).contains(
            "both(Calc) ↷ both @Test and @ParameterizedTest",
            "factory() ↷ @TestFactory is not supported in a @ComparisonTest class",
            "template(Calc) ↷ @TestTemplate is not supported in a @ComparisonTest class",
            "staticTest() ↷ " + invalidShape,
            "privateTest(Calc) ↷ " + invalidShape,
            "returning(Calc) ↷ " + invalidShape,
            "misplaced(Calc, int) ↷ " + count,
            "tooMany(int, Calc) ↷ " + count,
            "Inner ↷ @Nested classes are not supported in a @ComparisonTest class");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void rejectsSurplusArgumentsForAnInferredCount() {
        Run run = Run.of(selectClass(SurplusArguments.class));
        assertThat(run.leaves()).isEmpty();
        assertThat(run.tree(SurplusArguments.class.getName()))
                .contains("consumes 1 parameter but there were 2 arguments provided");
        assertThat(run.violations).isEmpty();
    }

    @ComparisonTest(CalcSource.class)
    static class SurplusArguments {
        @ParameterizedTest
        @CsvSource("1, 2")
        void compare(int value, Calc calc) {
            throw new AssertionError("an invalid argument set was invoked");
        }
    }

    /** Rerunning an unsupported member alone (its UniqueId) shows it skipped again, without a nested run. */
    @Test
    void unsupportedMembersCanBeSelectedByUniqueId() {
        Run run = Run.of(selectUniqueId(CLASS_ID + "/[method:factory()]"),
            selectUniqueId(CLASS_ID + "/[nested-class:Inner]"));
        assertThat(run.tree(Members.class.getName())).isEqualTo("""
                Members ✔
                  factory() ↷ @TestFactory is not supported in a @ComparisonTest class
                  Inner ↷ @Nested classes are not supported in a @ComparisonTest class
                """);
        assertThat(run.leaves()).isEmpty();
        TestIdentifier inner = run.node("Members > Inner");
        assertThat(inner.isTest()).isTrue();
        assertThat(inner.getLegacyReportingName()).isEqualTo(Members.Inner.class.getName());
        assertThat(run.violations).isEmpty();
    }

    @Test
    void anUnsupportedMemberHasNoChildren() {
        String leaf = CLASS_ID + "/[method:factory()]/[implementation:GOOD]";
        assertThatThrownBy(() -> Run.of(selectUniqueId(leaf)))
                .isInstanceOf(JUnitException.class)
                .hasMessageContaining("could not be resolved");
    }

    @ComparisonTest(CalcSource.class)
    @DisplayName("Members")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class Members {

        @Test
        void valid(Calc calc) {
            assertThat(calc).isNotNull();
        }

        @Test
        @ParameterizedTest
        void both(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @TestFactory
        Stream<DynamicTest> factory() {
            throw new AssertionError("an unsupported member was invoked");
        }

        @TestTemplate
        void template(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @Test
        static void staticTest() {
            throw new AssertionError("an unsupported member was invoked");
        }

        @Test
        private void privateTest(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @Test
        int returning(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @ParameterizedTest
        @ValueSource(ints = 1)
        void misplaced(Calc calc, int value) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @ParameterizedTest
        @ComparisonArguments(3)
        @ValueSource(ints = 1)
        void tooMany(int value, Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @Nested
        class Inner {

            @Test
            void inner() {
                assertThat(Members.this).isNotNull();
                throw new AssertionError("an unsupported member was invoked");
            }
        }
    }
}
