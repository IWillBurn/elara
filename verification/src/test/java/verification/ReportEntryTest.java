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

import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import examples.Calc;
import examples.CalcSource;
import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.platform.engine.reporting.FileEntry;
import org.junit.platform.launcher.TestIdentifier;

/** Report entries and files published by the user's tests arrive on the nodes of the published tree. */
class ReportEntryTest {

    @Test
    void entriesAndFilesArriveOnTheirNodes() {
        Run run = Run.of(selectClass(Publishing.class));
        assertThat(run.violations).isEmpty();
        assertThat(run.entries(run.node("Publishing"))).containsExactly(Map.of("phase", "beforeAll"));
        for (String variant : List.of("Good", "Buggy")) {
            TestIdentifier leaf = run.node("Publishing > publish(Calc, TestReporter) > " + variant);
            assertThat(run.entries(leaf)).containsExactly(Map.of("variant", variant));
            List<FileEntry> files = run.files(leaf);
            assertThat(files).hasSize(1);
            assertThat(files.get(0).getPath()).hasFileName(variant + ".txt").content().isEqualTo(variant);
        }
    }

    @ComparisonTest(source = CalcSource.class)
    @DisplayName("Publishing")
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class Publishing {

        @BeforeAll
        static void beforeAll(TestReporter reporter) {
            reporter.publishEntry("phase", "beforeAll");
        }

        @Test
        void publish(Calc calc, TestReporter reporter) {
            String variant = calc.getClass().getSimpleName();
            reporter.publishEntry("variant", variant);
            reporter.publishFile(variant + ".txt", MediaType.TEXT_PLAIN_UTF_8,
                path -> Files.writeString(path, variant));
        }
    }
}
