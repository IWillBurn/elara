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
 * Lifecycle per leaf: @BeforeEach/@AfterEach and a new instance of the class (instances 1 through 6),
 * @BeforeAll once. Compare with PlainLifecycleTest, the same class in plain Jupiter.
 *
 * The order of the leaves depends on the engine. A parameterized class over the implementations would run them
 * "by implementation": first all Good (instances 1 through 3), then all Buggy (instances 4 through 6). Elara runs
 * them in the order of the tree: per argument set Good, then Buggy.
 *
 * When this class is run alone, IntelliJ shows the "@BeforeAll" line at the end of the output. The callback runs first
 * and its output belongs to the root (the class). IntelliJ puts the root's output before the
 * children only if the root has a leaf among the children known before the run, otherwise after the whole tree. Here
 * the class has only containers below it (even @Test became a container with the Good/Buggy leaves), so the line is at
 * the bottom. PlainLifecycleTest has the leaf mulTwoByTwo(), so there it is at the top.
 *
 * Tree (actual run, ConsoleLauncher --details=tree):
 *
 * LifecycleTest ✔
 * ├─ mul(int, int, int, Calc) ✔
 * │  ├─ [1] 2, 3, 6 ✔
 * │  │  ├─ Good ✔
 * │  │  └─ Buggy ✔
 * │  └─ [2] 4, 5, 20 ✔
 * │     ├─ Good ✔
 * │     └─ Buggy ✘ expected: <20> but was: <21>
 * └─ mulTwoByTwo(Calc) ✔
 *    ├─ Good ✔
 *    └─ Buggy ✔
 *
 * Output: @BeforeAll, then for every leaf @BeforeEach instance #N, test, @AfterEach instance #N.
 */
package examples;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;

import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ComparisonTest(source = CalcSource.class)
// Elara supplies the implementation parameter on the generated test leaf.
@SuppressWarnings("JUnitMalformedDeclaration")
class LifecycleTest {

    private static final AtomicInteger INSTANCES = new AtomicInteger();

    private final int instance = INSTANCES.incrementAndGet();

    @BeforeAll
    static void beforeAll() {
        System.out.println("@BeforeAll");
    }

    @BeforeEach
    void setUp(Calc calc) {
        System.out.println("@BeforeEach  instance #" + instance + ", " + calc.getClass().getSimpleName());
    }

    @AfterEach
    void tearDown() {
        System.out.println("@AfterEach   instance #" + instance);
    }

    @ParameterizedTest(quoteTextArguments = false)
    @ComparisonArguments(3)
    @CsvSource({ "2, 3, 6", "4, 5, 20" })
    void mul(int a, int b, int expected, Calc calc) {
        System.out.println("test         mul(" + a + ", " + b + ")");
        assertEquals(expected, calc.mul(a, b));
    }

    @Test
    void mulTwoByTwo(Calc calc) {
        System.out.println("test         mulTwoByTwo");
        assertEquals(4, calc.mul(2, 2));
    }
}
