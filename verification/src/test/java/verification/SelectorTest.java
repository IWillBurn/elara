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
import static org.junit.platform.engine.discovery.ClassNameFilter.includeClassNamePatterns;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClasspathRoots;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectIteration;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectModule;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectPackage;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import fixtures.TaggedFixture;
import fixtures.candidates.CandidateFixture;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.JUnitException;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.launcher.TestIdentifier;

/** The remaining selectors of the Platform, and the UniqueIds that select nothing. */
class SelectorTest {

    private static final String MUL = ComparisonEngineTest.MUL;
    private static final String MUL_METHOD = ComparisonEngineTest.MUL_METHOD;

    /** IntelliJ reruns one argument set of a method as an iteration (0-based) of the method. */
    @Test
    void iterationOfAMethodIsAnArgumentSet() {
        Run run = Run.of(selectIteration(selectMethod("examples.MulTest#mul(int, int, int, examples.Calc)"), 1));
        assertThat(run.leaves()).containsExactly("MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Good",
            "MulTest > mul(int, int, int, Calc) > [2] 4, 5, 20 > Buggy");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void iterationOfAClassTemplateIsAClassInvocation() {
        Run run = Run.of(selectIteration(selectClass(ComparisonEngineTest.TemplateFixture.class), 1));
        assertThat(run.leaves()).hasSize(8)
                .allSatisfy(leaf -> assertThat(leaf).startsWith("TemplateFixture > [2] value = 8 > "));
        assertThat(run.violations).isEmpty();
    }

    /** As in Jupiter, the engine's own id is a known id that selects nothing. */
    @Test
    void engineIdSelectsNothing() {
        Run run = Run.of(selectUniqueId("[engine:elara]"));
        assertThat(run.leaves()).isEmpty();
    }

    /** Another engine's id is not Elara's business, even when it names a comparison class. */
    @Test
    void foreignUniqueIdIsIgnored() {
        Run run = Run.of(selectUniqueId("[engine:junit-jupiter]/[class:examples.MulTest]"));
        assertThat(run.leaves()).isEmpty();
    }

    @Test
    void uniqueIdsOfPositionsTheClassDoesNotHave() {
        for (String id : List.of(
                "[engine:elara]/[foo:bar]",
                "[engine:elara]/[class:no.such.Class]",
                "[engine:elara]/[class:" + SelectorTest.class.getName() + "]",
                MUL + "/[class-invocation:#1]",
                MUL + "/[implementation:GOOD]",
                MUL + "/[argument-set:#1]",
                MUL + "/[argument-set:#1]/[method:mulFourByFive(examples.Calc)]",
                MUL + "/[method:mulFourByFive(examples.Calc)]/[argument-set:#1]",
                MUL + "/[method:mulFourByFive(examples.Calc)]/[class:examples.MulTest]",
                MUL_METHOD + "/[argument-set:#1]/[implementation:NOPE]",
                MUL_METHOD + "/[argument-set:#0]")) {
            assertThatThrownBy(() -> Run.of(selectUniqueId(id))).as(id)
                    .isInstanceOf(JUnitException.class)
                    .hasMessageContaining("could not be resolved");
        }
    }

    /** A class or method that cannot be loaded is not Elara's: the Platform reports it. */
    @Test
    void unloadableClassAndMethodSelectors() {
        assertThatThrownBy(() -> Run.of(selectClass("no.such.Class")))
                .isInstanceOf(JUnitException.class)
                .hasMessageContaining("no.such.Class");
        assertThatThrownBy(() -> Run.of(selectMethod("examples.MulTest#noSuchMethod()")))
                .isInstanceOf(JUnitException.class)
                .hasMessageContaining("noSuchMethod");
    }

    @Test
    void classpathRootSelector() throws URISyntaxException {
        Path root = Path.of(TaggedFixture.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Run run = Run.of(request -> request.selectors(selectClasspathRoots(Set.of(root)))
                .filters(includeClassNamePatterns("fixtures\\.TaggedFixture")));
        assertThat(run.leaves()).hasSize(6).allSatisfy(leaf -> assertThat(leaf).startsWith("TaggedFixture > "));
        assertThat(run.violations).isEmpty();
    }

    @Test
    void moduleSelector() {
        Run run = Run.of(selectModule("no.such.module"));
        assertThat(run.leaves()).isEmpty();
    }

    /** Only annotated, static, non-abstract, non-private, named classes are candidates. */
    @Test
    void packageScanIgnoresClassesElaraCannotRun() {
        Run run = Run.of(selectPackage(CandidateFixture.class.getPackageName()));
        TestIdentifier elara = run.plan().getTestIdentifier(UniqueId.forEngine("elara"));
        assertThat(run.plan().getChildren(elara)).extracting(TestIdentifier::getDisplayName)
                .containsExactly("CandidateFixture");
        assertThat(run.leaves()).containsExactly("CandidateFixture > test(Calc) > Good",
            "CandidateFixture > test(Calc) > Buggy");
        assertThat(run.violations).isEmpty();
    }
}
