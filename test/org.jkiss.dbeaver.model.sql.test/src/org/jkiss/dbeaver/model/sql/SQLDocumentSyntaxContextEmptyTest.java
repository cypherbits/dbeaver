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
import org.jkiss.dbeaver.model.sql.semantics.SQLDocumentSyntaxContext;
import org.jkiss.dbeaver.model.sql.semantics.SQLQuerySymbolEntry;
import org.jkiss.dbeaver.model.sql.semantics.model.SQLQueryModel;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class SQLDocumentSyntaxContextEmptyTest extends DBeaverUnitTest {

    @Test
    public void contextReportsWhetherItContainsScriptItems() {
        SQLDocumentSyntaxContext context = new SQLDocumentSyntaxContext();
        Assertions.assertTrue(context.isEmpty());

        context.registerScriptItemContext("", mock(SQLQueryModel.class), 0, 10, true);

        Assertions.assertFalse(context.isEmpty());

        context.clear();

        Assertions.assertTrue(context.isEmpty());
    }

    @Test
    public void tokenLookupTracksEntryOffsetAndEnd() {
        SQLDocumentSyntaxContext context = new SQLDocumentSyntaxContext();
        SQLDocumentScriptItemSyntaxContext item = context.registerScriptItemContext(
            "",
            mock(SQLQueryModel.class),
            100,
            50,
            true
        );
        SQLQuerySymbolEntry entry = mock(SQLQuerySymbolEntry.class);
        when(entry.getInterval()).thenReturn(new Interval(0, 3));
        item.registerToken(5, entry);

        Assertions.assertSame(entry, context.findToken(107));
        Assertions.assertEquals(105, context.getLastAccessedTokenOffset());
        Assertions.assertEquals(109, context.getLastAccessedTokenEnd());

        Assertions.assertSame(entry, context.findToken(108));
        Assertions.assertEquals(105, context.getLastAccessedTokenOffset());
        Assertions.assertEquals(109, context.getLastAccessedTokenEnd());

        Assertions.assertNull(context.findToken(110));
        Assertions.assertEquals(Integer.MAX_VALUE, context.getLastAccessedTokenOffset());
        Assertions.assertEquals(Integer.MAX_VALUE, context.getLastAccessedTokenEnd());
    }
}
