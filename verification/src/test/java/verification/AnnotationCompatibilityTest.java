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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class AnnotationCompatibilityTest {

    @Test
    void composedTestKeepsItsExtensionAndResolvesOnlyTheImplementationParameter() {
        ComposedTestFixture.EVENTS.clear();
        Run run = Run.of(selectClass(ComposedTestFixture.class));

        assertPassed(run, ComposedTestFixture.class, 2);
        assertThat(ComposedTestFixture.EVENTS).containsExactly("Good", "Buggy");
    }

    @Test
    void composedParameterizedTestResolvesFactoryParametersAndIndexedObjectArguments() {
        FactoryFixture.EVENTS.clear();
        Run run = Run.of(selectClass(FactoryFixture.class));

        assertPassed(run, FactoryFixture.class, 2);
        assertThat(FactoryFixture.EVENTS).containsExactly("source", "before Good", "before Buggy");
    }

    @Test
    void classArgumentsAndImplementationCanShareAnAssignableConstructorType() {
        Run run = Run.of(selectClass(ClassArgumentsFixture.class));

        assertPassed(run, ClassArgumentsFixture.class, 2);
    }

    @Test
    void composedLocalSourcesAreResolvedAgainstTheUserClass() {
        Run run = Run.of(selectClass(LocalSourceFixture.class));

        assertPassed(run, LocalSourceFixture.class, 4);
    }

    @Test
    void instanceConditionsUseTheOuterInstanceForEachImplementation() {
        Run run = Run.of(selectClass(ConditionFixture.class));

        assertPassed(run, ConditionFixture.class, 2);
        assertThat(run.tree(ConditionFixture.class.getName()))
                .contains("Buggy ↷ instance enabled check", "Buggy ↷ instance disabled check");
    }

    @Test
    void instanceConditionMustDeclareAPrimitiveBooleanResult() {
        Run run = Run.of(selectClass(InvalidConditionFixture.class));

        String tree = run.tree(InvalidConditionFixture.class.getName());
        assertThat(run.leaves()).as(tree).hasSize(2);
        assertThat(tree.lines()).filteredOn(line -> line.contains("must return a boolean")).hasSize(2);
        assertThat(run.violations).isEmpty();
    }

    @Test
    void disabledParameterizedLeavesAreSkippedAfterReadingSources() {
        Run run = Run.of(selectClass(DisabledFixture.class));

        String tree = run.tree(DisabledFixture.class.getName());
        assertThat(run.leaves()).as(tree).isEmpty();
        assertThat(tree).contains("Good ↷ skipped leaf", "Buggy ↷ skipped leaf", "✘ failed source");
        assertThat(run.violations).isEmpty();
    }

    private static void assertPassed(Run run, Class<?> fixture, int expectedLeaves) {
        String tree = run.tree(fixture.getName());
        assertThat(run.leaves()).as(tree).hasSize(expectedLeaves);
        assertThat(tree.lines()).filteredOn(line -> line.matches(".*(?:Good|Buggy) ✔")).hasSize(expectedLeaves);
        assertThat(run.violations).isEmpty();
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @Test
    @ExtendWith(ComposedExtension.class)
    @interface ComposedTest {
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("ComposedTestFixture")
    @SuppressWarnings("NewClassNamingConvention")
    static class ComposedTestFixture {

        static final List<String> EVENTS = new ArrayList<>();

        @ComposedTest
        void compare(Object input, Calc implementation) {
            assertThat(input).isEqualTo("input");
        }
    }

    @NullMarked
    public static class ComposedExtension implements BeforeEachCallback, ParameterResolver {

        @Override
        public void beforeEach(ExtensionContext context) {
            assertThat(context.getRequiredTestMethod().isAnnotationPresent(ComposedTest.class)).isTrue();
            ComposedTestFixture.EVENTS.add(context.getDisplayName());
        }

        @Override
        public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
            return parameter.getParameter().getType() == Object.class;
        }

        @Override
        public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
            return "input";
        }
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @ParameterizedTest
    @MethodSource("cases")
    @ExtendWith(FactoryExtension.class)
    @interface ComposedParameterizedTest {
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("FactoryFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class FactoryFixture {

        static final List<String> EVENTS = new ArrayList<>();

        static Stream<Object> cases(String input) {
            EVENTS.add("source");
            return Stream.of(input);
        }

        @ComposedParameterizedTest
        @ComparisonArguments(1)
        void compare(Object input, Calc implementation) {
            assertThat(input).isEqualTo("source input");
        }
    }

    @NullMarked
    public static class FactoryExtension implements ParameterResolver, BeforeEachCallback, BeforeAllCallback {

        @Override
        public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
            return parameter.getDeclaringExecutable().getName().equals("cases")
                    && context.getRequiredTestMethod().getName().equals("compare");
        }

        @Override
        public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
            assertThat(context.getRequiredTestClass()).isEqualTo(FactoryFixture.class);
            return "source input";
        }

        @Override
        public void beforeEach(ExtensionContext context) {
            FactoryFixture.EVENTS.add("before " + context.getDisplayName());
        }

        @Override
        public void beforeAll(ExtensionContext context) {
            throw new AssertionError("source parameter resolution must not register lifecycle callbacks on the class");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @ParameterizedClass
    @ValueSource(strings = "class input")
    @DisplayName("ClassArgumentsFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class ClassArgumentsFixture {

        private final Calc implementation;

        ClassArgumentsFixture(Object input, Calc implementation) {
            assertThat(input).isEqualTo("class input");
            this.implementation = implementation;
        }

        @Test
        void compare(Calc subject) {
            assertThat(subject).isSameAs(implementation);
        }
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @MethodSource("localCases")
    @interface LocalSource {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @FieldSource("LOCAL_VALUES")
    @interface LocalFieldSource {
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("LocalSourceFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class LocalSourceFixture {

        @SuppressWarnings("unused") // Read by the composed @FieldSource.
        static final List<String> LOCAL_VALUES = List.of("field");

        static Stream<String> localCases() {
            return Stream.of("local");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @LocalSource
        void compare(String input, Calc implementation) {
            assertThat(input).isEqualTo("local");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @LocalFieldSource
        void compareField(String input, Calc implementation) {
            assertThat(input).isEqualTo("field");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("DisabledFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class DisabledFixture {

        @ParameterizedTest
        @ComparisonArguments(1)
        @Disabled("skipped leaf")
        @ValueSource(strings = "value")
        void skip(String input, Calc implementation) {
            throw new AssertionError("disabled test body");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @Disabled
        @MethodSource("failedSource")
        void failsAtSource(String input, Calc implementation) {
            throw new AssertionError("disabled test body");
        }

        static Stream<String> failedSource() {
            throw new IllegalStateException("failed source");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("InvalidConditionFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class InvalidConditionFixture {

        @Test
        @EnabledIf("invalid")
        void compare(Calc implementation) {
            throw new AssertionError("test with an invalid condition");
        }

        private Boolean invalid() {
            throw new AssertionError("condition with an invalid return type");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("ConditionFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention", "ClassCanBeRecord"})
    static class ConditionFixture {

        private final Calc implementation;

        ConditionFixture(Calc implementation) {
            this.implementation = implementation;
        }

        @Test
        @EnabledIf(value = "good", disabledReason = "instance enabled check")
        void enabled(Calc subject) {
            assertThat(subject).isInstanceOf(Calc.Good.class);
        }

        @Test
        @DisabledIf(value = "buggy", disabledReason = "instance disabled check")
        void disabled(Calc subject) {
            assertThat(subject).isInstanceOf(Calc.Good.class);
        }

        private boolean good(ExtensionContext context) {
            return implementation instanceof Calc.Good && context.getDisplayName().equals("Good");
        }

        private boolean buggy() {
            return implementation instanceof Calc.Buggy;
        }
    }
}
