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

/**
 * What the discovery request selected in one comparison class: the union of the selected {@link Position}s. A class
 * selector selects {@link Position#CLASS}; a UniqueId of a leaf selects that one leaf.
 */
record Selection(List<Position> positions) {

    Selection {
        positions = List.copyOf(positions);
    }

    /** Whether the node at {@code node} is selected, lies within a selected subtree or above a selected node. */
    boolean includes(Position node) {
        return positions.stream().anyMatch(selected -> selected.overlaps(node));
    }

    /** Whether the whole subtree of the node at {@code node} is selected. */
    boolean includesWhole(Position node) {
        return positions.stream().anyMatch(selected -> selected.covers(node));
    }
}
