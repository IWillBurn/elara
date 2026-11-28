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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Records what differs between the variants: when @BeforeAll and the argument source run, the order of the leaves,
 * the implementation the constructor receives and what TestInfo reports. Run by VariantPropertiesTest only.
 */
@ComparisonTest(source = CalcSource.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
@SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention", "ClassCanBeRecord"})
public class PropertiesFixture {

    public static final List<String> EVENTS = Collections.synchronizedList(new ArrayList<>());

    private final Calc constructed;

    public PropertiesFixture(Calc calc) {
        constructed = calc;
    }

    static IntStream numbers() {
        EVENTS.add("source");
        return IntStream.of(1, 2);
    }

    @BeforeAll
    static void beforeAll() {
        EVENTS.add("@BeforeAll");
    }

    @ParameterizedTest
    @ComparisonArguments(1)
    @MethodSource("numbers")
    void param(int x, Calc calc, TestInfo info) {
        EVENTS.add("param " + x + " " + describe(calc, info));
    }

    @Test
    void plain(Calc calc, TestInfo info) {
        EVENTS.add("plain " + describe(calc, info));
    }

    private String describe(Calc calc, TestInfo info) {
        return calc.getClass().getSimpleName() + ", constructor: " + constructed.getClass().getSimpleName()
                + ", TestInfo: " + info.getDisplayName();
    }
}
