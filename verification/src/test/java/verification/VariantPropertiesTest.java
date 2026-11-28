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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.util.List;

import fixtures.PropertiesFixture;
import org.junit.jupiter.api.Test;

/**
 * The properties in which the variants differ, as one ordered list of events of PropertiesFixture. Every
 * variant asserts its own actual values here, so the variant branches can be compared side by side.
 */
class VariantPropertiesTest {

    @Test
    void properties() {
        PropertiesFixture.EVENTS.clear();
        Run run = Run.of(selectClass(PropertiesFixture.class));
        assertEquals(List.of(), run.violations);
        assertEquals(List.of(
            "@BeforeAll",                                                          // once per class
            "source",                                                              // once, not per implementation
            "param 1 Good, constructor: Good, TestInfo: Good",                     // TestInfo: the implementation
            "param 1 Buggy, constructor: Buggy, TestInfo: Buggy",                  // natural order: per argument set
            "param 2 Good, constructor: Good, TestInfo: Good",
            "param 2 Buggy, constructor: Buggy, TestInfo: Buggy",
            "plain Good, constructor: Good, TestInfo: Good",
            "plain Buggy, constructor: Buggy, TestInfo: Buggy"),
            PropertiesFixture.EVENTS);
    }
}
