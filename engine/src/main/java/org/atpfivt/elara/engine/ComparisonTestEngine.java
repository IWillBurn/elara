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
package org.atpfivt.elara.engine;

import static org.apiguardian.api.API.Status.INTERNAL;

import java.util.Optional;

import org.apiguardian.api.API;
import org.junit.platform.engine.EngineDiscoveryRequest;
import org.junit.platform.engine.ExecutionRequest;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.TestEngine;
import org.junit.platform.engine.UniqueId;

/**
 * The Elara, registered through ServiceLoader: runs the {@code @ComparisonTest} classes.
 * Discovery builds the published tree of the selected classes ({@link Discovery}); execution generates a carrier
 * class per class and lets the real Jupiter run it in a nested Launcher ({@link Execution}).
 */
@API(status = INTERNAL, since = "0.1")
public final class ComparisonTestEngine implements TestEngine {

    static final String ENGINE_ID = "elara";

    /** Instantiated by the JUnit Platform through {@code ServiceLoader}; not meant to be called directly. */
    public ComparisonTestEngine() {
    }

    @Override
    public String getId() {
        return ENGINE_ID;
    }

    @Override
    public Optional<String> getGroupId() {
        return Optional.of("org.atpfivt.elara");
    }

    @Override
    public Optional<String> getArtifactId() {
        return Optional.of("elara");
    }

    @Override
    public TestDescriptor discover(EngineDiscoveryRequest request, UniqueId uniqueId) {
        return Discovery.discover(request, uniqueId);
    }

    @Override
    public void execute(ExecutionRequest request) {
        Execution.execute(request);
    }
}
