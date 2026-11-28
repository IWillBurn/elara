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

import java.util.List;

import examples.Calc;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonSource;
import org.atpfivt.elara.api.ComparisonTest;
import org.atpfivt.elara.api.Variant;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.support.TypeBasedParameterResolver;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The current variant is injected as the enum, as {@link Variant}, or as an interface in between. */
@NullMarked
class VariantParameterTest {

    @Test
    void injectsTheVariantAsEnumInterfaceOrOwnInterface() {
        Run run = Run.of(selectClass(Receives.class));
        String tree = run.tree(Receives.class.getName());
        assertThat(run.leaves()).as(tree).hasSize(10);
        assertThat(tree).doesNotContain("✘", "↷");
        assertThat(run.violations).isEmpty();
    }

    /** An interface of the project between the enum and {@link Variant}. */
    interface Named extends Variant {
        String label();
    }

    @ComparisonTest(source = Source.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class Receives {
        private final Variant constructed;

        Receives(Variant variant) {
            constructed = variant;
        }

        @BeforeEach
        void before(Backend backend, TestInfo info) {
            assertThat(backend).isSameAs(constructed);
            assertThat(info.getDisplayName()).isEqualTo(backend.testName());
        }

        @Test
        void asEnum(Backend backend, TestInfo info) {
            assertThat(backend).isSameAs(constructed);
            assertThat(info.getDisplayName()).isEqualTo(backend.testName());
        }

        @Test
        void asVariant(Variant variant, TestInfo info) {
            assertThat(variant).isSameAs(constructed);
            assertThat(info.getDisplayName()).isEqualTo(variant.testName());
        }

        @Test
        void asOwnInterface(Named named, TestInfo info) {
            assertThat(named).isSameAs(constructed);
            assertThat(info.getDisplayName()).isEqualTo(named.label());
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 2})
        @ComparisonArguments(1)
        void afterArguments(int input, Variant variant, Backend backend, Calc calc) {
            assertThat(input).isPositive();
            assertThat(variant).isSameAs(backend);
            assertThat(calc.mul(4, 5)).isEqualTo(backend == Backend.BUGGY ? 21 : 20);
        }

        @AfterEach
        void after(Variant variant) {
            assertThat(variant).isSameAs(constructed);
        }
    }

    enum Backend implements Named {
        GOOD("Good"),
        BUGGY("Buggy");

        private final String label;

        Backend(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public String testName() {
            return label;
        }
    }

    /** Supplies the calculators of the examples module for the two backends. */
    static class Source implements ComparisonSource<Backend> {
        @Override
        public Class<Backend> variantType() {
            return Backend.class;
        }

        @Override
        public List<ParameterResolver> parameterResolvers(Backend variant) {
            return List.of(new TypeBasedParameterResolver<Calc>() {
                @Override
                public Calc resolveParameter(ParameterContext parameter, ExtensionContext context) {
                    return variant == Backend.GOOD ? new Calc.Good() : new Calc.Buggy();
                }
            });
        }
    }
}
