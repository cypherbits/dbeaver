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
package org.jkiss.dbeaver.model.sql.semantics;

import org.jkiss.code.NotNull;
import org.jkiss.dbeaver.model.sql.semantics.model.SQLQueryModel;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class SQLDocumentSyntaxContextTest extends DBeaverUnitTest {

    @Test
    public void forEachScriptItemVisitsItemsInAscendingOffsetOrder() {
        SQLDocumentSyntaxContext context = new SQLDocumentSyntaxContext();
        SQLQueryModel model = Mockito.mock(SQLQueryModel.class);
        for (int offset : new int[]{100, 20, 60, 80, 40, 60}) {
            context.registerScriptItemContext("item@" + offset, model, offset, 10, true);
        }

        List<Integer> visitedOffsets = new ArrayList<>();
        List<SQLDocumentScriptItemSyntaxContext> visitedItems = new ArrayList<>();
        context.forEachScriptItem((offset, item) -> {
            Assertions.assertNotNull(item);
            SQLScriptItemAtOffset found = context.findScriptItem(offset);
            Assertions.assertNotNull(found);
            Assertions.assertSame(item, found.item);
            visitedOffsets.add(offset);
            visitedItems.add(item);
        });

        Assertions.assertEquals(List.of(20, 40, 60, 80, 100), visitedOffsets);
        Assertions.assertEquals(visitedOffsets.size(), visitedItems.size());

        List<SQLScriptItemAtOffset> snapshot = context.getScriptItems();
        Assertions.assertEquals(snapshot.size(), visitedOffsets.size());
        for (int i = 0; i < snapshot.size(); i++) {
            Assertions.assertEquals(snapshot.get(i).offset, visitedOffsets.get(i));
            Assertions.assertSame(snapshot.get(i).item, visitedItems.get(i));
        }
    }

    @Test
    public void forEachScriptItemDoesNotInvokeCallbackForEmptyContext() {
        SQLDocumentSyntaxContext context = new SQLDocumentSyntaxContext();
        int[] calls = {0};
        context.forEachScriptItem((offset, item) -> calls[0]++);
        Assertions.assertEquals(0, calls[0]);
        Assertions.assertTrue(context.getScriptItems().isEmpty());
    }

    @Test
    public void forEachScriptItemSkipsTombstonesAfterRemovals() throws ReflectiveOperationException {
        SQLDocumentSyntaxContext context = new SQLDocumentSyntaxContext();
        SQLQueryModel model = Mockito.mock(SQLQueryModel.class);
        int itemCount = 2000;
        for (int i = 0; i < itemCount; i++) {
            context.registerScriptItemContext("select " + i, model, i * 32, 20, false);
        }
        for (int k = 0; k < 6; k++) {
            int start = (100 + k * 280) * 32;
            int length = 70 * 32;
            context.applyDelta(start, length, length);
        }

        int[] tombstoneEntries = {0};
        scriptItemsOf(context).forEachEntry((offset, item) -> {
            if (item == null) {
                tombstoneEntries[0]++;
            }
        });
        Assertions.assertTrue(tombstoneEntries[0] > 0, "scenario should retain tombstone nodes");

        List<SQLScriptItemAtOffset> snapshot = context.getScriptItems();
        List<SQLScriptItemAtOffset> visited = new ArrayList<>();
        context.forEachScriptItem((offset, item) -> {
            Assertions.assertNotNull(item, "tombstone entries must be filtered out");
            visited.add(new SQLScriptItemAtOffset(offset, item));
        });

        Assertions.assertTrue(snapshot.size() < itemCount, "removals should drop script items");
        Assertions.assertEquals(snapshot.size(), visited.size());
        for (int i = 0; i < snapshot.size(); i++) {
            Assertions.assertEquals(snapshot.get(i).offset, visited.get(i).offset);
            Assertions.assertSame(snapshot.get(i).item, visited.get(i).item);
        }
    }

    @Test
    public void forEachScriptItemMatchesOutlineMapDeduplication() throws ReflectiveOperationException {
        SQLDocumentSyntaxContext context = new SQLDocumentSyntaxContext();
        SQLQueryModel model = Mockito.mock(SQLQueryModel.class);
        SQLDocumentScriptItemSyntaxContext first = context.registerScriptItemContext("first", model, 10, 5, true);
        SQLDocumentScriptItemSyntaxContext second = context.registerScriptItemContext("second", model, 20, 5, true);
        SQLDocumentScriptItemSyntaxContext shared = context.registerScriptItemContext("shared", model, 50, 5, true);
        scriptItemsOf(context).put(150, shared);

        Map<SQLDocumentScriptItemSyntaxContext, Integer> streamOutline = context.getScriptItems().stream()
            .collect(Collectors.toMap(
                e -> e.item,
                e -> e.offset,
                (a, b) -> a,
                LinkedHashMap::new
            ));
        Map<SQLDocumentScriptItemSyntaxContext, Integer> visitorOutline = new LinkedHashMap<>();
        context.forEachScriptItem((offset, item) -> visitorOutline.putIfAbsent(item, offset));

        Assertions.assertEquals(new ArrayList<>(streamOutline.entrySet()), new ArrayList<>(visitorOutline.entrySet()));
        Assertions.assertEquals(List.of(first, second, shared), new ArrayList<>(visitorOutline.keySet()));
        Assertions.assertEquals(10, visitorOutline.get(first));
        Assertions.assertEquals(50, visitorOutline.get(shared));
    }

    @SuppressWarnings("unchecked")
    @NotNull
    private static OffsetKeyedTreeMap<SQLDocumentScriptItemSyntaxContext> scriptItemsOf(
        @NotNull SQLDocumentSyntaxContext context
    ) throws ReflectiveOperationException {
        Field field = SQLDocumentSyntaxContext.class.getDeclaredField("scriptItems");
        field.setAccessible(true);
        return (OffsetKeyedTreeMap<SQLDocumentScriptItemSyntaxContext>) field.get(context);
    }
}
