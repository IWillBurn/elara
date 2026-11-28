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

import static examples.CalcSource.CalcVariant.BUGGY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectIteration;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import examples.Calc;
import examples.CalcSource;
import examples.CalcSource.CalcVariant;
import org.atpfivt.elara.api.ComparisonTest;
import org.atpfivt.elara.api.Skip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.platform.commons.JUnitException;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestIdentifier;

/**
 * {@code @RepeatedTest} methods: one container per repetition with a leaf per implementation, Jupiter's
 * {@code RepetitionInfo} and failure threshold (counted per implementation), selection by UniqueId and iteration.
 */
class RepetitionTest {

    private static final String REPEAT = "[engine:elara]/[class:examples.RepeatTest]";
    private static final String MUL = REPEAT
            + "/[method:mulFourByRepetition(org.junit.jupiter.api.RepetitionInfo, examples.Calc)]";
    private static final String MUL_PATH = "RepeatTest > mulFourByRepetition(RepetitionInfo, Calc)";

    @Test
    void repeatTestTree() {
        Run run = Run.of(selectClass("examples.RepeatTest"));
        assertThat(run.tree("examples.RepeatTest")).isEqualTo("""
                RepeatTest ✔
                  mulFourByRepetition(RepetitionInfo, Calc) ✔
                    repetition 1 of 5 ✔
                      Good ✔
                      Buggy ✔
                    repetition 2 of 5 ✔
                      Good ✔
                      Buggy ✔
                    repetition 3 of 5 ✔
                      Good ✔
                      Buggy ✔
                    repetition 4 of 5 ✔
                      Good ✔
                      Buggy ✔
                    repetition 5 of 5 ✔
                      Good ✔
                      Buggy ✘ expected: <20> but was: <21>
                  mulFourByFive(Calc) ✔
                    attempt 1 ✔
                      Good ✔
                      Buggy ✘ expected: <20> but was: <21>
                    attempt 2 ✔
                      Good ✔
                      Buggy ↷ Failure threshold [1] exceeded
                    attempt 3 ✔
                      Good ✔
                      Buggy ↷ Failure threshold [1] exceeded
                """);
        assertThat(run.violations).isEmpty();
    }

    /** A repetition is a container with the method as its source; the ids and legacy names follow the argument sets. */
    @Test
    void repetitionIdsAndNames() {
        Run run = Run.of(selectClass("examples.RepeatTest"));
        MethodSource method = MethodSource.from("examples.RepeatTest", "mulFourByRepetition",
            "org.junit.jupiter.api.RepetitionInfo, examples.Calc");
        TestIdentifier repetition = run.node(MUL_PATH + " > repetition 5 of 5");
        assertThat(repetition.isContainer()).isTrue();
        assertThat(repetition.getUniqueId()).isEqualTo(MUL + "/[repetition:#5]");
        assertThat(repetition.getLegacyReportingName()).isEqualTo("mulFourByRepetition(RepetitionInfo, Calc)[5]");
        assertThat(repetition.getSource()).contains(method);
        TestIdentifier leaf = run.node(MUL_PATH + " > repetition 5 of 5 > Buggy");
        assertThat(leaf.isTest()).isTrue();
        assertThat(leaf.getUniqueId()).isEqualTo(MUL + "/[repetition:#5]/[implementation:BUGGY]");
        assertThat(leaf.getLegacyReportingName()).isEqualTo("mulFourByRepetition(RepetitionInfo, Calc)[5][BUGGY]");
        assertThat(leaf.getSource()).contains(method);
    }

    @Test
    void oneRepetitionCanBeRerun() {
        Run run = Run.of(selectUniqueId(MUL + "/[repetition:#5]"));
        assertThat(run.leaves()).containsExactly(MUL_PATH + " > repetition 5 of 5 > Good",
            MUL_PATH + " > repetition 5 of 5 > Buggy");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void oneLeafOfARepetitionCanBeRerun() {
        Run run = Run.of(selectUniqueId(MUL + "/[repetition:#2]/[implementation:BUGGY]"));
        assertThat(run.leaves()).containsExactly(MUL_PATH + " > repetition 2 of 5 > Buggy");
        assertThat(run.violations).isEmpty();
    }

    /** IntelliJ reruns one repetition as an iteration (0-based) of the method. */
    @Test
    void iterationOfARepeatedMethodIsARepetition() {
        Run run = Run.of(selectIteration(selectMethod("examples.RepeatTest#mulFourByFive(examples.Calc)"), 2));
        assertThat(run.leaves()).containsExactly("RepeatTest > mulFourByFive(Calc) > attempt 3 > Good",
            "RepeatTest > mulFourByFive(Calc) > attempt 3 > Buggy");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void repetitionsTheMethodDoesNotHave() {
        for (String id : List.of(MUL + "/[repetition:#6]/[implementation:GOOD]", MUL + "/[repetition:#0]",
                REPEAT + "/[repetition:#1]", REPEAT + "/[method:mulFourByFive(examples.Calc)]/[implementation:GOOD]")) {
            assertThatThrownBy(() -> Run.of(selectUniqueId(id))).as(id)
                    .isInstanceOf(JUnitException.class)
                    .hasMessageContaining("could not be resolved");
        }
    }

    /** RepetitionInfo in the test and in @BeforeEach; the failure count and the threshold are per implementation. */
    @Test
    void repetitionInfoAndFailureThresholdPerImplementation() {
        Info.SEEN.clear();
        Run run = Run.of(selectClass(Info.class));
        assertThat(run.tree(Info.class.getName())).isEqualTo("""
                Info ✔
                  info(RepetitionInfo, CalcVariant) ✔
                    info(RepetitionInfo, CalcVariant) :: repetition 1 of 3 ✔
                      Good ✔
                      Buggy ✘ flaky
                    info(RepetitionInfo, CalcVariant) :: repetition 2 of 3 ✔
                      Good ✔
                      Buggy ✘ flaky
                    info(RepetitionInfo, CalcVariant) :: repetition 3 of 3 ✔
                      Good ✔
                      Buggy ↷ Failure threshold [2] exceeded
                """);
        assertThat(Info.SEEN).containsExactly(
            "GOOD 1/3 failures 0 threshold 2",
            "BUGGY 1/3 failures 0 threshold 2",
            "GOOD 2/3 failures 0 threshold 2",
            "BUGGY 2/3 failures 1 threshold 2",
            "GOOD 3/3 failures 0 threshold 2");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void skipsApplyToEveryRepetition() {
        Run run = Run.of(selectClass(Skipped.class));
        assertThat(run.tree(Skipped.class.getName())).isEqualTo("""
                Skipped ✔
                  skipped(Calc) ✔
                    repetition 1 of 2 ✔
                      Good ✔
                      Buggy ↷ skipped by @Skip
                    repetition 2 of 2 ✔
                      Good ✔
                      Buggy ↷ skipped by @Skip
                """);
        assertThat(run.violations).isEmpty();
    }

    /** The configuration errors Jupiter reports when it runs a @RepeatedTest are reported at discovery. */
    @Test
    void invalidRepeatedTestsAreSkippedWithTheReason() {
        Run run = Run.of(selectClass(Invalid.class));
        assertThat(run.leaves()).isEmpty();
        assertThat(run.tree(Invalid.class.getName())).isEqualTo("""
                Invalid ✔
                  blank(Calc) ↷ @RepeatedTest must be declared with a non-empty name
                  both(Calc) ↷ both @Test and @RepeatedTest
                  threshold(Calc) ↷ @RepeatedTest must declare a 'failureThreshold' greater than zero and less than \
                the total number of repetitions [2]
                  zero(Calc) ↷ @RepeatedTest must be declared with a positive 'value'
                """);
        assertThat(run.violations).isEmpty();
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Info")
    @SuppressWarnings("JUnitMalformedDeclaration")
    static class Info {

        static final List<String> SEEN = new CopyOnWriteArrayList<>();

        private int beforeEach;

        @BeforeEach
        void before(RepetitionInfo info) {
            beforeEach = info.getCurrentRepetition();
        }

        @RepeatedTest(value = 3, failureThreshold = 2, name = RepeatedTest.LONG_DISPLAY_NAME)
        void info(RepetitionInfo info, CalcVariant variant) {
            assertThat(info.getCurrentRepetition()).isEqualTo(beforeEach);
            SEEN.add(variant + " " + info.getCurrentRepetition() + "/" + info.getTotalRepetitions()
                + " failures " + info.getFailureCount() + " threshold " + info.getFailureThreshold());
            if (variant == BUGGY) {
                fail("flaky");
            }
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Skipped")
    @SuppressWarnings("JUnitMalformedDeclaration")
    static class Skipped {

        @RepeatedTest(2)
        @Skip("BUGGY")
        void skipped(Calc calc) {
            assertThat(calc).isInstanceOf(Calc.Good.class);
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Invalid")
    @TestMethodOrder(MethodOrderer.MethodName.class)
    @SuppressWarnings("JUnitMalformedDeclaration")
    static class Invalid {

        @Test
        @RepeatedTest(2)
        void both(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @RepeatedTest(0)
        void zero(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @RepeatedTest(value = 2, failureThreshold = 2)
        void threshold(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }

        @RepeatedTest(value = 2, name = " ")
        void blank(Calc calc) {
            throw new AssertionError("an unsupported member was invoked");
        }
    }
}
