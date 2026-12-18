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
package org.jkiss.dbeaver.model.sql.semantics.context;

import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.dbeaver.model.runtime.VoidProgressMonitor;
import org.jkiss.dbeaver.model.sql.semantics.SQLQueryVariablesSubset;
import org.jkiss.dbeaver.model.struct.DBSEntity;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.LinkedList;
import java.util.List;
import java.util.Set;

public class SQLQueryConnectionDummyContextTest {

    private static class IndexTrackingLinkedList<E> extends LinkedList<E> {
        private int indexedGetCalls;

        @Override
        public E get(int index) {
            this.indexedGetCalls++;
            return super.get(index);
        }
    }

    @Test
    public void findRealTablesIteratesNonRandomAccessListWithoutIndexedAccess() {
        SQLQueryConnectionDummyContext context = new SQLQueryConnectionDummyContext(
            BasicSQLDialect.INSTANCE, SQLQueryVariablesSubset.EMPTY, Set.of("id"), Set.of());
        IndexTrackingLinkedList<String> tableName = new IndexTrackingLinkedList<>();
        tableName.addAll(List.of("catalog", "schema", "table"));

        List<DBSEntity> tables = context.findRealTables(new VoidProgressMonitor(), tableName);

        Assertions.assertEquals(1, tables.size());
        Assertions.assertEquals("table", tables.getFirst().getName());
        Assertions.assertEquals(0, tableName.indexedGetCalls);
        Assertions.assertSame(
            tables.getFirst(),
            context.findRealTables(new VoidProgressMonitor(), List.of("catalog", "schema", "table")).getFirst()
        );
    }
}
