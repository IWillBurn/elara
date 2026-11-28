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

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.MethodDescriptor;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.MethodOrdererContext;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.support.TypeBasedParameterResolver;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.support.ParameterDeclarations;

/** How the user's annotations reach the generated classes: sources, extensions, conditions, order and names. */
class AnnotationTranslationTest {

    static Stream<String> externalValues() {
        return Stream.of("external");
    }

    static boolean isGood(ExtensionContext context) {
        return context.getDisplayName().equals("Good");
    }

    @Test
    void repeatedAndImplicitSourcesReachTheArgumentSets() {
        Run run = Run.of(selectClass(Sources.class));
        String tree = run.tree(Sources.class.getName());
        assertThat(leavesPerMethod(run)).as(tree).containsExactlyInAnyOrderEntriesOf(Map.of(
            "methods(String, Calc)", 4L, "fields(String, Calc)", 4L, "values(String, Calc)", 4L,
            "factoryNamedLikeTheMethod(String, Calc)", 2L, "qualified(String, Calc)", 2L,
            "provided(String, Calc)", 2L, "cyclic(String, Calc)", 2L));
        assertThat(tree).doesNotContain("✘");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void repeatedExtensionsReachTheLeaf() {
        Run run = Run.of(selectClass(TwoExtensions.class));
        assertPassed(run, TwoExtensions.class, 2);
    }

    @Test
    void composedAndQualifiedConditions() {
        Run run = Run.of(selectClass(Conditions.class));
        String tree = run.tree(Conditions.class.getName());
        assertThat(run.leaves()).as(tree).hasSize(3);
        assertThat(tree.lines()).filteredOn(line -> line.endsWith("Good ✔")).hasSize(3);
        assertThat(tree).contains("Buggy ↷ composed disabled", "Buggy ↷ composed enabled",
            "Buggy ↷ qualified condition");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void disabledClassIsSkippedAsAWhole() {
        Run run = Run.of(selectClass(DisabledClass.class));
        String tree = run.tree(DisabledClass.class.getName());
        assertThat(run.leaves()).as(tree).isEmpty();
        assertThat(tree).startsWith("DisabledClass ↷ the whole class\n");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void deprecatedClassRuns() {
        Run run = Run.of(selectClass(DeprecatedClass.class));
        assertPassed(run, DeprecatedClass.class, 2);
    }

    @Test
    void methodOrderDisplayNamesAndParameterlessTests() {
        Run run = Run.of(selectClass(Ordered.class));
        assertThat(run.tree(Ordered.class.getName())).isEqualTo("""
                Ordered ✔
                  named first ✔
                    Good ✔
                    Buggy ✔
                  second method (Calc) ✔
                    Good ✔
                    Buggy ✔
                  no parameters ✔
                    Good ✔
                    Buggy ✔
                """);
        assertThat(run.violations).isEmpty();
    }

    @Test
    void userMethodOrdererSeesTheUserClass() {
        ByTag.SEEN.clear();
        Run run = Run.of(selectClass(TagOrdered.class));
        assertThat(run.leaves()).containsExactly("TagOrdered > a(Calc) > Good", "TagOrdered > a(Calc) > Buggy",
            "TagOrdered > b(Calc) > Good", "TagOrdered > b(Calc) > Buggy", "TagOrdered > untagged(Calc) > Good",
            "TagOrdered > untagged(Calc) > Buggy");
        assertThat(ByTag.SEEN).contains(TagOrdered.class);
        assertThat(run.violations).isEmpty();
    }

    private static void assertPassed(Run run, Class<?> fixture, int expectedLeaves) {
        String tree = run.tree(fixture.getName());
        assertThat(run.leaves()).as(tree).hasSize(expectedLeaves);
        assertThat(tree.lines()).filteredOn(line -> line.matches(".*(?:Good|Buggy) ✔")).hasSize(expectedLeaves);
        assertThat(run.violations).isEmpty();
    }

    private static Map<String, Long> leavesPerMethod(Run run) {
        return run.leaves().stream().map(path -> path.split(" > ")[1]).collect(groupingBy(identity(), counting()));
    }

    /** Two annotations that compose each other: the expansion must terminate. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.METHOD, ElementType.ANNOTATION_TYPE})
    @Pong
    @MethodSource("cyclic")
    @interface Ping {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.METHOD, ElementType.ANNOTATION_TYPE})
    @Ping
    @interface Pong {
    }

    @NullMarked
    public static class Provider implements ArgumentsProvider {

        @Override
        public Stream<? extends Arguments> provideArguments(ParameterDeclarations parameters,
                ExtensionContext context) {
            return Stream.of(Arguments.of("provided"));
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Sources")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention", "unused"})
    static class Sources {

        static final List<String> A = List.of("a");
        static final List<String> B = List.of("b");

        static Stream<String> one() {
            return Stream.of("one");
        }

        static Stream<String> two() {
            return Stream.of("two");
        }

        static Stream<String> factoryNamedLikeTheMethod() {
            return Stream.of("same name");
        }

        static Stream<String> cyclic() {
            return Stream.of("cyclic");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @MethodSource("one")
        @MethodSource("two")
        void methods(String input, Calc calc) {
            assertThat(input).isIn("one", "two");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @FieldSource("A")
        @FieldSource("B")
        void fields(String input, Calc calc) {
            assertThat(input).isIn("a", "b");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @ValueSource(strings = "v1")
        @ValueSource(strings = "v2")
        void values(String input, Calc calc) {
            assertThat(input).isIn("v1", "v2");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @MethodSource
        void factoryNamedLikeTheMethod(String input, Calc calc) {
            assertThat(input).isEqualTo("same name");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @MethodSource("verification.AnnotationTranslationTest#externalValues")
        void qualified(String input, Calc calc) {
            assertThat(input).isEqualTo("external");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @ArgumentsSource(Provider.class)
        void provided(String input, Calc calc) {
            assertThat(input).isEqualTo("provided");
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @Ping
        void cyclic(String input, Calc calc) {
            assertThat(input).isEqualTo("cyclic");
        }
    }

    @NullMarked
    public static class FirstResolver extends TypeBasedParameterResolver<String> {

        @Override
        public String resolveParameter(ParameterContext parameter, ExtensionContext context) {
            return "first";
        }
    }

    @NullMarked
    public static class SecondResolver extends TypeBasedParameterResolver<Integer> {

        @Override
        public Integer resolveParameter(ParameterContext parameter, ExtensionContext context) {
            return 2;
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("TwoExtensions")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class TwoExtensions {

        @Test
        @ExtendWith(FirstResolver.class)
        @ExtendWith(SecondResolver.class)
        void twoExtensions(Calc calc, String first, Integer second) {
            assertThat(first).isEqualTo("first");
            assertThat(second).isEqualTo(2);
        }
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @DisabledIf(value = "buggy", disabledReason = "composed disabled")
    @interface NotOnBuggy {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @EnabledIf(value = "good", disabledReason = "composed enabled")
    @interface OnlyOnGood {
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Conditions")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention", "ClassCanBeRecord"})
    static class Conditions {

        private final Calc implementation;

        Conditions(Calc implementation) {
            this.implementation = implementation;
        }

        @Test
        @NotOnBuggy
        void composedDisabled(Calc subject) {
            assertThat(subject).isInstanceOf(Calc.Good.class);
        }

        @Test
        @OnlyOnGood
        void composedEnabled(Calc subject) {
            assertThat(subject).isInstanceOf(Calc.Good.class);
        }

        @Test
        @EnabledIf(value = "verification.AnnotationTranslationTest#isGood", disabledReason = "qualified condition")
        void qualifiedCondition(Calc subject) {
            assertThat(subject).isInstanceOf(Calc.Good.class);
        }

        private boolean buggy() {
            return implementation instanceof Calc.Buggy;
        }

        private boolean good() {
            return implementation instanceof Calc.Good;
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("DisabledClass")
    @Disabled("the whole class")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class DisabledClass {

        @Test
        void test(Calc calc) {
            throw new AssertionError("a test of a disabled class was invoked");
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("DeprecatedClass")
    @Deprecated
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class DeprecatedClass {

        @Test
        void test(Calc calc) {
            assertThat(calc.mul(1, 1)).isEqualTo(1);
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Ordered")
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    @DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class Ordered {

        @Test
        @Order(2)
        void second_method(Calc calc) {
            assertThat(calc.mul(1, 1)).isEqualTo(1);
        }

        @Test
        @Order(1)
        @DisplayName("named first")
        void first(Calc calc) {
            assertThat(calc.mul(1, 1)).isEqualTo(1);
        }

        @Test
        @Order(3)
        void no_parameters() {
        }
    }

    /** Orders by the first tag of each method; records the classes Jupiter and Elara hand it. */
    @NullMarked
    public static class ByTag implements MethodOrderer {

        static final List<Class<?>> SEEN = new ArrayList<>();

        @Override
        public void orderMethods(MethodOrdererContext context) {
            SEEN.add(context.getTestClass());
            assertThat(context.getConfigurationParameter("no.such.parameter")).isEmpty();
            context.getMethodDescriptors().sort(Comparator.comparing(ByTag::key));
        }

        private static String key(MethodDescriptor method) {
            if (!method.isAnnotated(Tag.class)) {
                return "~";
            }
            assertThat(method.findAnnotation(Tag.class)).isPresent();
            return method.findRepeatableAnnotations(Tag.class).get(0).value();
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("TagOrdered")
    @TestMethodOrder(ByTag.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class TagOrdered {

        @Test
        void untagged(Calc calc) {
        }

        @Test
        @Tag("b")
        void b(Calc calc) {
        }

        @Test
        @Tag("a")
        void a(Calc calc) {
        }
    }
}
