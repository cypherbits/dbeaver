/*
 * DBeaver - Universal Database Manager
 * Copyright (C) 2010-2026 DBeaver Corp and others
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
package org.jkiss.dbeaver.model.lsm.test;

import org.jkiss.dbeaver.model.sql.semantics.OffsetKeyedTreeMap;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class OffsetKeyedTreeMapFindFloorTest extends DBeaverUnitTest {

    @Test
    public void findFloorMatchesIteratorAcrossMutations() {
        Random random = new Random(12345);
        for (int trial = 0; trial < 20; trial++) {
            OffsetKeyedTreeMap<String> map = new OffsetKeyedTreeMap<>();
            List<Integer> inserted = new ArrayList<>();
            int maxKey = 0;
            int count = 1 + random.nextInt(80);
            for (int i = 0; i < count; i++) {
                int key = random.nextInt(500);
                if (map.put(key, "v" + key) == null) {
                    inserted.add(key);
                }
                maxKey = Math.max(maxKey, key);
            }
            assertFloorMatchesIterator(map, -5, maxKey + 5);

            if (!inserted.isEmpty()) {
                Collections.shuffle(inserted, random);
                int removals = inserted.size() / 2;
                for (int i = 0; i < removals; i++) {
                    map.removeAt(inserted.get(i));
                }
                assertFloorMatchesIterator(map, -5, maxKey + 5);
            }

            int position = random.nextInt(Math.max(1, maxKey));
            int delta = 1 + random.nextInt(30);
            map.applyOffset(position, delta);
            assertFloorMatchesIterator(map, -5, maxKey + delta + 5);

            map.clear();
            assertFloorMatchesIterator(map, -5, maxKey + delta + 5);
        }

        OffsetKeyedTreeMap<String> single = new OffsetKeyedTreeMap<>();
        single.put(10, "x");
        assertFloorMatchesIterator(single, -1, 15);
        single.put(2, "y");
        assertFloorMatchesIterator(single, -1, 15);
        single.removeAt(10);
        assertFloorMatchesIterator(single, -1, 15);
        single.put(20, "z");
        assertFloorMatchesIterator(single, -1, 25);
    }

    private static void assertFloorMatchesIterator(OffsetKeyedTreeMap<String> map, int minPosition, int maxPosition) {
        for (int position = minPosition; position <= maxPosition; position++) {
            int[] offsetOut = new int[1];
            String actual = map.findFloor(position, offsetOut);
            OffsetKeyedTreeMap.NodesIterator<String> iterator = map.nodesIteratorAt(position);
            String expected = iterator.getCurrValue();
            int expectedOffset = iterator.getCurrOffset();
            if (expected == null && iterator.prev()) {
                expected = iterator.getCurrValue();
                expectedOffset = iterator.getCurrOffset();
            }
            Assertions.assertEquals(expected, actual, "value at position " + position);
            Assertions.assertEquals(expected, map.findFloor(position), "overload value at position " + position);
            if (expected != null) {
                Assertions.assertEquals(expectedOffset, offsetOut[0], "offset at position " + position);
            }
        }
    }
}
