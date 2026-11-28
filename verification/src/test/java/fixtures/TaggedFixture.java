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
package fixtures;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tags on methods, for a TagFilter. Run by PlatformContractTest only. */
@ComparisonTest(source = CalcSource.class)
@SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention", "EmptyMethod"})
public class TaggedFixture {

    @Test
    @Tag("fast")
    void fast(Calc calc) {
    }

    @Test
    void untagged(Calc calc) {
    }

    @ParameterizedTest
    @ComparisonArguments(1)
    @ValueSource(ints = 1)
    @Tag("fast")
    void parameterized(int x, Calc calc) {
    }
}
