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
package org.jkiss.dbeaver.model.sql;

import org.antlr.v4.runtime.misc.Interval;
import org.jkiss.dbeaver.model.sql.semantics.SQLDocumentScriptItemSyntaxContext;
import org.jkiss.dbeaver.model.sql.semantics.SQLQuerySymbolEntry;
import org.jkiss.dbeaver.model.sql.semantics.SQLTokenEntryAtOffset;
import org.jkiss.dbeaver.model.sql.semantics.model.SQLQueryModel;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Array;
import java.lang.reflect.Field;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class SQLDocumentScriptItemSyntaxContextIndexTest extends DBeaverUnitTest {

    @Test
    public void tokenIndexSupportsUnsortedRegistrationAndDuplicates() {
        SQLDocumentScriptItemSyntaxContext context = createContext();
        SQLQuerySymbolEntry first = token(3);
        SQLQuerySymbolEntry second = token(3);
        SQLQuerySymbolEntry unsorted = token(3);
        SQLQuerySymbolEntry duplicate = token(3);
        context.registerToken(5, first);
        context.registerToken(20, second);
        context.registerToken(10, unsorted);
        context.registerToken(20, duplicate);

        Assertions.assertSame(first, lookup(context, 5));
        Assertions.assertSame(unsorted, lookup(context, 12));
        SQLTokenEntryAtOffset atDuplicate = context.findToken(22);
        Assertions.assertNotNull(atDuplicate);
        Assertions.assertEquals(20, atDuplicate.offset);
        Assertions.assertSame(duplicate, atDuplicate.entry);
        Assertions.assertNull(context.findToken(14));
        Assertions.assertNull(context.findToken(4));
    }

    @Test
    public void tokenIndexApplyDeltaAndClearBehaveLikeMap() {
        SQLDocumentScriptItemSyntaxContext context = createContext();
        SQLQuerySymbolEntry first = token(2);
        SQLQuerySymbolEntry second = token(2);
        context.registerToken(10, first);
        context.registerToken(20, second);

        context.applyDelta(10, 0, 3);
        Assertions.assertSame(first, lookup(context, 13));
        Assertions.assertSame(second, lookup(context, 23));
        Assertions.assertNull(context.findToken(12));

        context.applyDelta(15, 0, 5);
        Assertions.assertSame(second, lookup(context, 28));
        Assertions.assertNull(context.findToken(27));

        Assertions.assertThrows(UnsupportedOperationException.class, () -> context.applyDelta(10, 0, -1));
        Assertions.assertThrows(UnsupportedOperationException.class, () -> context.applyDelta(10, 1, 1));

        context.clear();
        Assertions.assertNull(context.findToken(13));
        Assertions.assertNull(context.findToken(28));
        SQLQuerySymbolEntry afterClear = token(2);
        context.registerToken(4, afterClear);
        Assertions.assertSame(afterClear, lookup(context, 4));
    }

    @Test
    public void tokenIndexRejectsNegativeOldLength() {
        SQLDocumentScriptItemSyntaxContext context = createContext();
        SQLQuerySymbolEntry entry = token(2);
        context.registerToken(10, entry);

        Assertions.assertThrows(UnsupportedOperationException.class, () -> context.applyDelta(0, -1, 0));
        Assertions.assertEquals(100, context.length());
        Assertions.assertSame(entry, lookup(context, 10));
    }

    @Test
    public void tokenIndexAllocatesArraysLazilyAndReleasesThemOnClear() throws Exception {
        SQLDocumentScriptItemSyntaxContext lazy = createContext();
        Assertions.assertEquals(0, arrayLength(lazy, "offsets"));
        Assertions.assertEquals(0, arrayLength(lazy, "tokens"));

        for (int i = 0; i < 100; i++) {
            lazy.registerToken(i * 2, token(2));
        }
        Assertions.assertTrue(arrayLength(lazy, "offsets") >= 100);
        Assertions.assertTrue(arrayLength(lazy, "tokens") >= 100);

        lazy.clear();
        Assertions.assertEquals(0, arrayLength(lazy, "offsets"));
        Assertions.assertEquals(0, arrayLength(lazy, "tokens"));
        Assertions.assertNull(lazy.findToken(10));

        SQLQuerySymbolEntry reused = token(2);
        lazy.registerToken(10, reused);
        Assertions.assertSame(reused, lookup(lazy, 10));
    }

    private static SQLDocumentScriptItemSyntaxContext createContext() {
        return new SQLDocumentScriptItemSyntaxContext(0, "", mock(SQLQueryModel.class), 100);
    }

    private static SQLQuerySymbolEntry token(int stop) {
        SQLQuerySymbolEntry entry = mock(SQLQuerySymbolEntry.class);
        when(entry.getInterval()).thenReturn(new Interval(0, stop));
        return entry;
    }

    private static SQLQuerySymbolEntry lookup(SQLDocumentScriptItemSyntaxContext context, int offset) {
        SQLTokenEntryAtOffset result = context.findToken(offset);
        return result == null ? null : result.entry;
    }

    private static int arrayLength(SQLDocumentScriptItemSyntaxContext context, String fieldName) throws Exception {
        Field field = SQLDocumentScriptItemSyntaxContext.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return Array.getLength(field.get(context));
    }
}
