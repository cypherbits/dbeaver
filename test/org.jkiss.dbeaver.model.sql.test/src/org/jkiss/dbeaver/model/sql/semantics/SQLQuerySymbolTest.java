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

import org.jkiss.dbeaver.model.stm.STMTreeNode;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;

public class SQLQuerySymbolTest extends DBeaverUnitTest {

    @Test
    public void singleEntryIsMaterializedOnDemand() {
        SQLQuerySymbol symbol = new SQLQuerySymbol("S");
        SQLQuerySymbolEntry only = entry("S", "s");
        symbol.registerEntry(only);

        Assertions.assertEquals(1, symbol.getEntries().size());
        Assertions.assertTrue(symbol.getEntries().contains(only));
        Assertions.assertSame(symbol.getEntries(), symbol.getEntries());
    }

    @Test
    public void entriesAreMaterializedLazilyAndStayLive() {
        SQLQuerySymbol symbol = new SQLQuerySymbol("A");
        SQLQuerySymbolEntry first = entry("A", "a");
        symbol.registerEntry(first);
        symbol.registerEntry(first);

        SQLQuerySymbolEntry second = entry("A", "a");
        symbol.registerEntry(second);

        Assertions.assertEquals(2, symbol.getEntries().size());
        Assertions.assertTrue(symbol.getEntries().contains(first));
        Assertions.assertTrue(symbol.getEntries().contains(second));
        Assertions.assertSame(symbol.getEntries(), symbol.getEntries());

        symbol.getEntries().remove(first);
        Assertions.assertEquals(1, symbol.getEntries().size());

        SQLQuerySymbolEntry third = entry("A", "a");
        symbol.getEntries().clear();
        symbol.registerEntry(third);
        Assertions.assertEquals(1, symbol.getEntries().size());
        Assertions.assertTrue(symbol.getEntries().contains(third));
    }

    @Test
    public void wrongNameRegistrationLeavesEntriesEmpty() {
        SQLQuerySymbol symbol = new SQLQuerySymbol("A");
        Assertions.assertThrows(
            IllegalStateException.class,
            () -> symbol.registerEntry(entry("B", "b"))
        );
        Assertions.assertTrue(symbol.getEntries().isEmpty());
    }

    @Test
    public void mergeCopiesLiveEntriesAndUpdatesSymbols() {
        SQLQuerySymbol left = new SQLQuerySymbol("A");
        SQLQuerySymbolEntry leftEntry = entry("A", "a");
        left.registerEntry(leftEntry);

        SQLQuerySymbol right = new SQLQuerySymbol("A");
        SQLQuerySymbolEntry foreign = entry("B", "b");
        right.getEntries().add(foreign);

        SQLQuerySymbol merged = left.merge(right);

        Assertions.assertEquals(2, merged.getEntries().size());
        Assertions.assertTrue(merged.getEntries().contains(leftEntry));
        Assertions.assertTrue(merged.getEntries().contains(foreign));
        Assertions.assertSame(merged, leftEntry.getSymbol());
        Assertions.assertSame(merged, foreign.getSymbol());
    }

    private static SQLQuerySymbolEntry entry(String name, String rawName) {
        return new SQLQuerySymbolEntry(mock(STMTreeNode.class), name, rawName, null);
    }
}
