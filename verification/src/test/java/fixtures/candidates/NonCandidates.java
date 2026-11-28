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
package fixtures.candidates;

import static org.assertj.core.api.Assertions.assertThat;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.Test;

/** Not a candidate itself (not annotated); holds the nested, inner, local and anonymous classes that are not. */
@SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
public class NonCandidates {

    private NonCandidates() {
    }

    /** Not a candidate: private. */
    @ComparisonTest(source = CalcSource.class)
    private static class PrivateFixture {

        @Test
        void test(Calc calc) {
            throw new AssertionError("a private class was executed");
        }
    }

    /** Not a candidate: an inner class needs an enclosing instance. */
    @ComparisonTest(source = CalcSource.class)
    public class InnerFixture {

        @Test
        void test(Calc calc) {
            assertThat(NonCandidates.this).isNotNull();
            throw new AssertionError("an inner class was executed");
        }
    }

    /** Not a candidate: a local class. */
    public static Object local() {
        @ComparisonTest(source = CalcSource.class)
        class LocalFixture {
        }
        return new LocalFixture();
    }

    /** Not a candidate: an anonymous class. */
    public static Object anonymous() {
        return new Object() {
            @Override
            public String toString() {
                return "anonymous";
            }
        };
    }
}
