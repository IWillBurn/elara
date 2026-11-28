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
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectPackage;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;
import static org.junit.platform.engine.discovery.PackageNameFilter.excludePackageNames;

import java.util.List;

import fixtures.FinalFixture;
import fixtures.TaggedFixture;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.JUnitException;
import org.junit.platform.launcher.TagFilter;

/** How Elara keeps the rules of the JUnit Platform: filters, unknown UniqueIds, cancellation, a broken class. */
class PlatformContractTest {

    /** A TagFilter removes nodes after discovery; the execution must not bring them back. */
    @Test
    void tagFilter() {
        Run run = Run.of(request -> request.selectors(selectClass(TaggedFixture.class))
                .filters(TagFilter.includeTags("fast")));
        assertThat(run.violations).isEmpty();
        assertThat(run.leaves()).containsExactlyInAnyOrder("TaggedFixture > fast(Calc) > Good",
            "TaggedFixture > fast(Calc) > Buggy",
            "TaggedFixture > parameterized(int, Calc) > [1] x = 1 > Good",
            "TaggedFixture > parameterized(int, Calc) > [1] x = 1 > Buggy");
    }

    /** The class name and package name filters apply to the classes found in a package, as in Jupiter. */
    @Test
    void packageNameFilter() {
        assertThat(Run.of(selectPackage("examples")).leaves()).contains("MulTest > mulFourByFive(Calc) > Buggy");
        Run filtered = Run.of(request -> request.selectors(selectPackage("examples"))
                .filters(excludePackageNames("examples")));
        assertThat(filtered.leaves()).isEmpty();
    }

    /** A UniqueId Elara cannot resolve (here of a renamed method) is a discovery error, as in Jupiter. */
    @Test
    void unknownUniqueId() {
        String renamed = "[engine:elara]/[class:examples.MulTest]/[method:renamed(examples.Calc)]";
        assertThatThrownBy(() -> Run.of(selectUniqueId(renamed)))
                .isInstanceOf(JUnitException.class)
                .hasMessageContaining("could not be resolved");
    }

    @Test
    void malformedUniqueIds() {
        String method = ComparisonEngineTest.MUL_METHOD;
        for (String malformed : List.of(
                method.replace("[method:", "[nested-class:"),
                method + "/[implementation:GOOD]",
                method + "/[argument-set:#01]",
                method + "/[argument-set:1]")) {
            assertThatThrownBy(() -> Run.of(selectUniqueId(malformed))).as(malformed)
                    .isInstanceOf(JUnitException.class)
                    .hasMessageContaining("could not be resolved");
        }
    }

    /** A cancelled run (fail-fast) skips what the nested Jupiter has not started yet. */
    @Test
    void cancellation() {
        Run run = Run.cancelledAfterFirstTest(selectClass("examples.MulTest"));
        assertThat(run.violations).isEmpty();
        assertThat(run.leaves()).containsExactly("MulTest > mul(int, int, int, Calc) > [1] 2, 3, 6 > Good");
    }

    /** A class that cannot run fails alone, with the reason; the other classes run. */
    @Test
    void invalidClassFailsAlone() {
        Run run = Run.of(selectClass(FinalFixture.class), selectClass("examples.MulTest"));
        assertThat(run.violations).isEmpty();
        assertThat(run.tree(FinalFixture.class.getName())).isEqualTo("FinalFixture ✘ @ComparisonTest"
                + " fixtures.FinalFixture: the class must not be final: Elara runs it through a generated subclass\n");
        assertThat(run.leaves()).filteredOn(leaf -> leaf.startsWith("MulTest > ")).hasSize(6);
    }
}
