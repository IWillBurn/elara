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

import java.util.List;

import org.atpfivt.elara.engine.ComparisonClass.Implementation;
import org.atpfivt.elara.engine.ComparisonClass.TestMethod;
import org.atpfivt.elara.engine.MirrorNode.ClassNode;

/** One generated nested class per selected method, with all implementations needed for this run. */
record CarrierPlan(TestMethod method, List<Implementation> implementations) {

    static List<CarrierPlan> forClass(ClassNode classNode) {
        if (classNode.model().classTemplate()) {
            return classNode.model().testMethods().stream()
                    .filter(method -> classNode.selection().includes(Position.CLASS.withMember(method.id())))
                    .map(method -> new CarrierPlan(method, selectedImplementations(classNode, method)))
                    .toList();
        }
        // Static descriptors already reflect the outer Launcher's post-discovery filters.
        return classNode.staticMethods().stream().map(node -> new CarrierPlan(node.method(),
            node.method().parameterized() ? selectedImplementations(classNode, node.method())
                    : node.staticImplementations())).toList();
    }

    private static List<Implementation> selectedImplementations(ClassNode classNode, TestMethod method) {
        Position position = Position.CLASS.withMember(method.id());
        return classNode.model().implementations().stream()
                .filter(implementation ->
                    classNode.selection().includes(position.withImplementation(implementation.name())))
                .toList();
    }
}
