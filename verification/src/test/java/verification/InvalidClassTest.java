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

import java.util.List;

import examples.Calc;
import examples.CalcSource;
import examples.CalcSource.CalcVariant;
import org.atpfivt.elara.api.ComparisonSource;
import org.atpfivt.elara.api.ComparisonTest;
import org.atpfivt.elara.api.Variant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.platform.commons.JUnitException;

/** A class Elara cannot analyze or run fails as a whole, with the reason, and does not affect the other classes. */
@NullMarked
class InvalidClassTest {

    @Test
    void sourceWithoutVariants() {
        assertProblem(EmptyVariants.class,
            "cannot analyze the class: java.lang.IllegalArgumentException: the comparison source lists no variants");
    }

    @Test
    void duplicateVariantNames() {
        assertProblem(DuplicateVariants.class,
            "cannot analyze the class: java.lang.IllegalArgumentException: duplicate comparison variant name: GOOD");
    }

    @Test
    void sourceThatCannotBeInstantiated() {
        assertProblem(BrokenSource.class,
            "cannot analyze the class: java.lang.IllegalStateException: the source constructor fails");
    }

    @Test
    void variantWithoutDisplayName() {
        assertProblem(NamelessVariant.class,
            "cannot analyze the class: java.lang.NullPointerException: variant display name");
    }

    /** As in Jupiter, a failed {@code @BeforeAll} fails the class; its tests are not reported. */
    @Test
    void beforeAllFailureFailsTheClass() {
        Run run = Run.of(selectClass(BeforeAllFails.class), selectClass("examples.MulTest"));
        assertThat(run.tree(BeforeAllFails.class.getName())).isEqualTo("""
                BeforeAllFails ✘ beforeAll fails
                  test(Calc) (not executed)
                    Good (not executed)
                    Buggy (not executed)
                """);
        assertThat(run.leaves()).filteredOn(leaf -> leaf.startsWith("MulTest > ")).hasSize(6);
        assertThat(run.violations).isEmpty();
    }

    /**
     * A Jupiter discovery error of the user class (here a non-static {@code @BeforeAll}): the outer Jupiter reports it
     * when it sees the class itself; when only Elara selects the class, the nested run reports it on the class.
     */
    @Test
    void jupiterDiscoveryErrorFailsTheClass() {
        assertThatThrownBy(() -> Run.of(selectClass(NonStaticBeforeAll.class)))
                .isInstanceOf(JUnitException.class)
                .hasMessageContaining("must be static");

        Run run = Run.of(selectUniqueId("[engine:elara]/[class:" + NonStaticBeforeAll.class.getName() + "]"));
        String tree = run.tree(NonStaticBeforeAll.class.getName());
        assertThat(run.leaves()).as(tree).isEmpty();
        assertThat(tree).startsWith("NonStaticBeforeAll ✘ ").contains("must be static");
        assertThat(run.violations).isEmpty();
    }

    private static void assertProblem(Class<?> fixture, String problem) {
        Run run = Run.of(selectClass(fixture), selectClass("examples.MulTest"));
        assertThat(run.tree(fixture.getName()))
                .isEqualTo(fixture.getSimpleName() + " ✘ @ComparisonTest " + fixture.getName() + ": " + problem + "\n");
        assertThat(run.leaves()).filteredOn(leaf -> leaf.startsWith("MulTest > ")).hasSize(6);
        assertThat(run.violations).isEmpty();
    }

    @ComparisonTest(source = EmptySource.class)
    @DisplayName("EmptyVariants")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class EmptyVariants {

        @Test
        void test(Calc calc) {
            throw new AssertionError("an invalid class was executed");
        }
    }

    @ComparisonTest(source = DuplicateSource.class)
    @DisplayName("DuplicateVariants")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class DuplicateVariants {

        @Test
        void test(Calc calc) {
            throw new AssertionError("an invalid class was executed");
        }
    }

    @ComparisonTest(source = ThrowingSource.class)
    @DisplayName("BrokenSource")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class BrokenSource {

        @Test
        void test(Calc calc) {
            throw new AssertionError("an invalid class was executed");
        }
    }

    @ComparisonTest(source = NamelessSource.class)
    @DisplayName("NamelessVariant")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class NamelessVariant {

        @Test
        void test() {
            throw new AssertionError("an invalid class was executed");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("BeforeAllFails")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class BeforeAllFails {

        @BeforeAll
        static void beforeAll() {
            throw new IllegalStateException("beforeAll fails");
        }

        @Test
        void test(Calc calc) {
            throw new AssertionError("a test ran after @BeforeAll failed");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("NonStaticBeforeAll")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class NonStaticBeforeAll {

        @BeforeAll
        void beforeAll() {
            throw new AssertionError("an invalid lifecycle method was invoked");
        }

        @Test
        void test(Calc calc) {
            throw new AssertionError("a test of an invalid class was invoked");
        }
    }

    /** The calculators of {@link CalcSource} (which is final) behind a source that may be overridden. */
    static class DelegatingSource implements ComparisonSource<CalcVariant> {

        private final CalcSource delegate = new CalcSource();

        @Override
        public Class<CalcVariant> variantType() {
            return CalcVariant.class;
        }

        @Override
        public List<ParameterResolver> parameterResolvers(CalcVariant variant) {
            return delegate.parameterResolvers(variant);
        }
    }

    static class EmptySource extends DelegatingSource {

        @Override
        public List<CalcVariant> variants() {
            return List.of();
        }
    }

    static class DuplicateSource extends DelegatingSource {

        @Override
        public List<CalcVariant> variants() {
            return List.of(CalcVariant.GOOD, CalcVariant.GOOD);
        }
    }

    static final class ThrowingSource extends DelegatingSource {

        ThrowingSource() {
            throw new IllegalStateException("the source constructor fails");
        }
    }

    enum Nameless implements Variant {
        NONE;

        @Override
        public @Nullable String testName() {
            return null;
        }
    }

    static class NamelessSource implements ComparisonSource<Nameless> {

        @Override
        public Class<Nameless> variantType() {
            return Nameless.class;
        }

        @Override
        public List<ParameterResolver> parameterResolvers(Nameless variant) {
            return List.of();
        }
    }
}
