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
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonTest;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.params.AfterParameterizedClassInvocation;
import org.junit.jupiter.params.BeforeParameterizedClassInvocation;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.launcher.TestIdentifier;

/** Runs the example classes through the Launcher API like IntelliJ / Surefire and checks what they would show. */
class ComparisonEngineTest {

    static final String MUL = "[engine:elara]/[class:examples.MulTest]";
    static final String MUL_METHOD = MUL + "/[method:mul(int, int, int, examples.Calc)]";

    @Nullable Run run;

    @AfterEach
    void listenerContract() {
        if (run != null) {
            assertThat(run.violations).as("parent started before / finished after its children").isEmpty();
        }
    }

    @Test
    void mulTestTree() {
        run = Run.of(selectClass("examples.MulTest"));
        assertThat(run.tree("examples.MulTest")).isEqualTo("""
                MulTest ✔
                  mul(int, int, int, Calc) ✔
                    [1] 2, 3, 6 ✔
                      Good ✔
                      Buggy ✔
                    [2] 4, 5, 20 ✔
                      Good ✔
                      Buggy ✘ expected: <20> but was: <21>
                  mulFourByFive(Calc) ✔
                    Good ✔
                    Buggy ✘ expected: <20> but was: <21>
                """);
        // one CI row per leaf (Surefire uses the legacy reporting name)
        assertThat(run.all()).filteredOn(TestIdentifier::isTest).extracting(TestIdentifier::getLegacyReportingName)
                .containsExactlyInAnyOrder("mul(int, int, int, Calc)[1][GOOD]", "mul(int, int, int, Calc)[1][BUGGY]",
                    "mul(int, int, int, Calc)[2][GOOD]", "mul(int, int, int, Calc)[2][BUGGY]",
                    "mulFourByFive(Calc)[GOOD]", "mulFourByFive(Calc)[BUGGY]");
    }

    @Test
    void lifecycle() {
        run = Run.of(selectClass("examples.LifecycleTest"));
        String all = run.allOutput();
        assertThat(all.lines()).filteredOn(line -> line.startsWith("@BeforeAll"))
                .as("@BeforeAll once for all implementations").hasSize(1);
        assertThat(all.lines()).filteredOn(line -> line.startsWith("@BeforeEach"))
                .as("@BeforeEach once per leaf").hasSize(6);
        Set<String> instances = new HashSet<>();
        for (TestIdentifier leaf : run.all().stream().filter(TestIdentifier::isTest).toList()) {
            List<String> lines = run.output(leaf).lines().toList(); // @BeforeEach, test, @AfterEach of THIS leaf
            assertThat(lines).as(run.path(leaf)).hasSize(3);
            assertThat(lines.get(0)).matches("@BeforeEach {2}instance #\\d+, " + leaf.getDisplayName());
            assertThat(lines.get(2)).isEqualTo(lines.get(0).replaceAll(".*(#\\d+).*", "@AfterEach   instance $1"));
            instances.add(lines.get(0));
        }
        assertThat(instances).as("a new test instance per leaf").hasSize(6);
    }

    /** IDE gutter icon of a method: MethodSelector. */
    @Test
    void runOneMethod() {
        run = Run.of(selectMethod("examples.MulTest#mul(int, int, int, examples.Calc)"));
        assertThat(run.leaves()).containsExactly("MulTest > mul(int, int, int, Calc) > [1] 2, 3, 6 > Good",
            "MulTest > mul(int, int, int, Calc) > [1] 2, 3, 6 > Buggy",
            "MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Good",
            "MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Buggy");
    }

    /** IntelliJ's "Rerun Failed Tests": the UniqueIds of the failed leaves. */
    @Test
    void rerunLeaves() {
        String failedSet = MUL_METHOD + "/[argument-set:#2]/[implementation:BUGGY]";
        String failedTest = MUL + "/[method:mulFourByFive(examples.Calc)]/[implementation:BUGGY]";
        run = Run.of(selectUniqueId(failedSet), selectUniqueId(failedTest));
        assertThat(run.leaves()).containsExactly("MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Buggy",
            "MulTest > mulFourByFive(Calc) > Buggy");
        assertThat(run.all()).filteredOn(TestIdentifier::isTest).extracting(TestIdentifier::getUniqueIdObject)
                .as("same ids as before")
                .containsExactlyInAnyOrder(UniqueId.parse(failedSet), UniqueId.parse(failedTest));
    }

    @Test
    void rerunDifferentImplementationsAcrossArgumentSets() {
        RerunFixture.EVENTS.clear();
        String method = classId(RerunFixture.class) + "/[method:calc(int, examples.Calc)]";
        run = Run.of(selectUniqueId(method + "/[argument-set:#1]/[implementation:GOOD]"),
            selectUniqueId(method + "/[argument-set:#2]/[implementation:BUGGY]"),
            selectUniqueId(method + "/[argument-set:#3]/[implementation:GOOD]"));

        assertThat(run.leaves()).containsExactly("RerunFixture > calc(int, Calc) > [1] value = 1 > Good",
            "RerunFixture > calc(int, Calc) > [2] value = 2 > Buggy",
            "RerunFixture > calc(int, Calc) > [3] value = 3 > Good");
        assertThat(RerunFixture.EVENTS).containsExactly("beforeAll", "source", "new Good", "before Good", "1 Good",
            "after Good", "new Buggy", "before Buggy", "2 Buggy", "after Buggy",
            "new Good", "before Good", "3 Good", "after Good", "afterAll");
        assertThat(run.tree(RerunFixture.class.getName())).contains("Buggy ✘ intentional failure");
    }

    @Test
    void rerunLeafInOneClassInvocation() {
        RerunFixture.EVENTS.clear();
        String leaf = classId(TemplateFixture.class)
                + "/[class-invocation:#2]/[method:calc(int, examples.Calc)]/[argument-set:#1]/[implementation:GOOD]";
        run = Run.of(selectUniqueId(leaf));

        assertThat(run.leaves())
                .containsExactly("TemplateFixture > [2] value = 8 > calc(int, Calc) > [1] value = 1 > Good");
        assertThat(RerunFixture.EVENTS).containsExactly("beforeAll", "beforeInvocation 8", "source", "new Good",
            "before Good", "1 Good", "after Good", "afterInvocation 8", "afterAll");
    }

    @Test
    void rerunPlainLeafInOneClassInvocation() {
        RerunFixture.EVENTS.clear();
        String leaf = classId(TemplateFixture.class)
                + "/[class-invocation:#2]/[method:plain(examples.Calc)]/[implementation:GOOD]";
        run = Run.of(selectUniqueId(leaf));

        assertThat(run.leaves()).containsExactly("TemplateFixture > [2] value = 8 > plain(Calc) > Good");
        assertThat(RerunFixture.EVENTS).containsExactly("beforeAll", "beforeInvocation 8", "new Good", "before Good",
            "plain Good", "after Good", "afterInvocation 8", "afterAll");
    }

    @Test
    void rerunAcrossAllAndSpecificClassInvocations() {
        RerunFixture.EVENTS.clear();
        String classId = classId(TemplateFixture.class);
        String method = "/[method:calc(int, examples.Calc)]";
        run = Run.of(selectUniqueId(classId + method + "/[argument-set:#1]/[implementation:GOOD]"),
            selectUniqueId(classId + "/[class-invocation:#2]" + method + "/[argument-set:#3]/[implementation:GOOD]"));

        assertThat(run.leaves()).containsExactly(
            "TemplateFixture > [1] value = 7 > calc(int, Calc) > [1] value = 1 > Good",
            "TemplateFixture > [2] value = 8 > calc(int, Calc) > [1] value = 1 > Good",
            "TemplateFixture > [2] value = 8 > calc(int, Calc) > [3] value = 3 > Good");
    }

    private static String classId(Class<?> type) {
        return "[engine:elara]/[class:" + type.getName() + "]";
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("RerunFixture")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class RerunFixture {

        static final List<String> EVENTS = new ArrayList<>();
        private final Calc implementation;

        RerunFixture(Calc implementation) {
            this.implementation = implementation;
            EVENTS.add("new " + implementation.getClass().getSimpleName());
        }

        @BeforeAll
        static void beforeAll() {
            EVENTS.add("beforeAll");
        }

        @AfterAll
        static void afterAll() {
            EVENTS.add("afterAll");
        }

        @BeforeEach
        void before(Calc subject) {
            assertThat(subject).isSameAs(implementation);
            EVENTS.add("before " + subject.getClass().getSimpleName());
        }

        @AfterEach
        void after(Calc subject) {
            assertThat(subject).isSameAs(implementation);
            EVENTS.add("after " + subject.getClass().getSimpleName());
        }

        @Test
        void plain(Calc subject) {
            assertThat(subject).isSameAs(implementation);
            EVENTS.add("plain " + subject.getClass().getSimpleName());
        }

        static IntStream values() {
            EVENTS.add("source");
            return IntStream.of(1, 2, 3);
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @MethodSource("values")
        void calc(int value, Calc subject) {
            assertThat(subject).isSameAs(implementation);
            EVENTS.add(value + " " + subject.getClass().getSimpleName());
            if (subject instanceof Calc.Buggy) {
                throw new AssertionError("intentional failure");
            }
        }
    }

    @ParameterizedClass
    @ValueSource(ints = {7, 8})
    @DisplayName("TemplateFixture")
    @SuppressWarnings("NewClassNamingConvention")
    static class TemplateFixture extends RerunFixture {

        @Parameter
        @SuppressWarnings("unused") // Bound by Jupiter for the invocation callbacks.
        int value;

        TemplateFixture(Calc implementation) {
            super(implementation);
        }

        @BeforeParameterizedClassInvocation
        static void beforeInvocation(int value) {
            EVENTS.add("beforeInvocation " + value);
        }

        @AfterParameterizedClassInvocation
        static void afterInvocation(int value) {
            EVENTS.add("afterInvocation " + value);
        }
    }

    @Test
    void executionAnnotationsApplyToEachImplementation() {
        LeafAnnotations.SOURCE_CALLS.set(0);
        run = Run.of(selectClass(LeafAnnotations.class));

        String tree = run.tree(LeafAnnotations.class.getName());
        assertThat(LeafAnnotations.SOURCE_CALLS).as(tree).hasValue(1);
        assertThat(run.leaves()).as(tree).hasSize(7);
        assertThat(tree.lines()).filteredOn(line -> line.matches(".*(?:Good|Buggy) ✔")).hasSize(7);
        assertThat(tree).contains("Buggy ↷ Buggy excluded");
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("LeafAnnotations")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class LeafAnnotations {

        static final AtomicInteger SOURCE_CALLS = new AtomicInteger();

        static IntStream cases() {
            SOURCE_CALLS.incrementAndGet();
            return IntStream.of(2, 3);
        }

        @Test
        @Timeout(5)
        @ExtendWith(LeafExtension.class)
        void plain(Calc calc, String leaf) {
            assertThat(leaf).isEqualTo(calc.getClass().getSimpleName());
        }

        @ParameterizedTest
        @ComparisonArguments(1)
        @MethodSource("cases")
        @Timeout(5)
        @ExtendWith(LeafExtension.class)
        void parameterized(int value, Calc calc, String leaf) {
            assertThat(leaf).isEqualTo(calc.getClass().getSimpleName());
            assertThat(value).isGreaterThanOrEqualTo(2);
        }

        @Test
        @DisabledIf(value = "isBuggy", disabledReason = "Buggy excluded")
        void conditional(Calc calc) {
            assertThat(calc).isExactlyInstanceOf(Calc.Good.class);
        }

        static boolean isBuggy(ExtensionContext context) {
            return context.getDisplayName().equals("Buggy");
        }
    }

    @NullMarked
    public static class LeafExtension implements BeforeAllCallback, ParameterResolver {

        @Override
        public void beforeAll(ExtensionContext context) {
            throw new AssertionError("a method-level extension must not run beforeAll on the carrier");
        }

        @Override
        public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
            return parameter.getParameter().getType() == String.class;
        }

        @Override
        public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
            assertThat(context.getRequiredTestMethod().isAnnotationPresent(Timeout.class)).isTrue();
            return context.getDisplayName();
        }
    }

    @Test
    void parameterizedMethodWithTypeVariable() {
        run = Run.of(selectClass(GenericArgument.class));
        // the fixtures are compiled with -parameters, so Jupiter names the argument
        assertThat(run.leaves()).containsExactly(
            "GenericArgument > generic(CharSequence, Calc) > [1] arg = \"hello\" > Good",
            "GenericArgument > generic(CharSequence, Calc) > [1] arg = \"hello\" > Buggy");
        assertThat(run.tree(GenericArgument.class.getName())).contains("Good ✔", "Buggy ✔");
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("GenericArgument")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class GenericArgument {

        @ParameterizedTest
        @ComparisonArguments(1)
        @ValueSource(strings = "hello")
        <T extends CharSequence> void generic(T arg, Calc implementation) {
            assertThat(arg).isEqualTo("hello");
        }
    }

    @Test
    void rerunArgumentSet() {
        run = Run.of(selectUniqueId(MUL_METHOD + "/[argument-set:#2]"));
        assertThat(run.leaves()).containsExactly("MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Good",
            "MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Buggy");
    }

    @Test
    void outerJupiterDoesNotRunComparisonClassesAgain() {
        run = Run.of(selectClass("examples.MulTest"), selectClass("examples.PlainLifecycleTest"));
        TestIdentifier jupiter = run.plan().getTestIdentifier(UniqueId.forEngine("junit-jupiter"));
        assertThat(run.plan().getChildren(jupiter)).extracting(TestIdentifier::getDisplayName)
                .containsExactly("PlainLifecycleTest");
        assertThat(run.leaves()).filteredOn(path -> path.startsWith("MulTest > ")).hasSize(6);
        assertThat(run.leaves()).filteredOn(path -> path.startsWith("PlainLifecycleTest > ")).hasSize(3);
    }

    /** The nested Jupiter run must not run the plain classes of the same request a second time. */
    @Test
    void plainClassesRunOnce() {
        run = Run.of(selectClass("examples.MulTest"), selectClass("examples.PlainLifecycleTest"));
        assertThat(run.allOutput().lines()).filteredOn(line -> line.startsWith("@BeforeEach")).hasSize(3);
    }
}
