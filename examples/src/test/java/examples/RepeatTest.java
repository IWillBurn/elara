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
/*
 * @RepeatedTest: every repetition is a container with one leaf per implementation, like an argument set of a
 * parameterized test, so the implementations can be compared repetition by repetition. A RepetitionInfo parameter
 * tells the current repetition. The failure threshold is counted per implementation: once Buggy has failed, its
 * remaining attempts are skipped while Good goes on.
 *
 * Tree (actual run, ConsoleLauncher --details=tree):
 *
 * RepeatTest ✔
 * ├─ mulFourByRepetition(RepetitionInfo, Calc) ✔
 * │  ├─ repetition 1 of 5 ✔
 * │  │  ├─ Good ✔
 * │  │  └─ Buggy ✔
 * │  ├─ repetition 2 of 5 ✔
 * │  │  ├─ Good ✔
 * │  │  └─ Buggy ✔
 * │  ├─ repetition 3 of 5 ✔
 * │  │  ├─ Good ✔
 * │  │  └─ Buggy ✔
 * │  ├─ repetition 4 of 5 ✔
 * │  │  ├─ Good ✔
 * │  │  └─ Buggy ✔
 * │  └─ repetition 5 of 5 ✔
 * │     ├─ Good ✔
 * │     └─ Buggy ✘ expected: <20> but was: <21>
 * └─ mulFourByFive(Calc) ✔
 *    ├─ attempt 1 ✔
 *    │  ├─ Good ✔
 *    │  └─ Buggy ✘ expected: <20> but was: <21>
 *    ├─ attempt 2 ✔
 *    │  ├─ Good ✔
 *    │  └─ Buggy ↷ Failure threshold [1] exceeded
 *    └─ attempt 3 ✔
 *       ├─ Good ✔
 *       └─ Buggy ↷ Failure threshold [1] exceeded
 */
package examples;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;

@ComparisonTest(source = CalcSource.class)
@SuppressWarnings("JUnitMalformedDeclaration")
class RepeatTest {

    @RepeatedTest(5)
    void mulFourByRepetition(RepetitionInfo repetition, Calc calc) {
        int b = repetition.getCurrentRepetition();
        assertEquals(4 * b, calc.mul(4, b));      // Buggy is wrong on 4 * 5: the fifth repetition
    }

    @RepeatedTest(value = 3, failureThreshold = 1, name = "attempt {currentRepetition}")
    void mulFourByFive(Calc calc) {
        assertEquals(20, calc.mul(4, 5));         // Buggy fails attempt 1; its attempts 2 and 3 are skipped
    }
}
