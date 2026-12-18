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

import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

public class SQLQuerySelectEntitiesNamesTest extends DBeaverUnitTest {

    private static final String JOIN_QUERY =
        "SELECT * FROM orders JOIN customers ON orders.customer_id = customers.id";

    @Test
    public void unparsedGetterReturnsEmptyMutableListWithStableIdentity() {
        SQLQuery query = new SQLQuery(null, "SELECT 1");
        List<String> names = query.getAllSelectEntitiesNames();

        Assertions.assertNotNull(names);
        Assertions.assertTrue(names.isEmpty());
        Assertions.assertSame(names, query.getAllSelectEntitiesNames());

        names.add("manual");
        Assertions.assertEquals(List.of("manual"), query.getAllSelectEntitiesNames());
    }

    @Test
    public void joinParsePopulatesPreviouslyObtainedListInPlace() {
        SQLQuery query = new SQLQuery(null, JOIN_QUERY);
        List<String> names = query.getAllSelectEntitiesNames();
        Assertions.assertTrue(names.isEmpty());

        Assertions.assertEquals(SQLQueryType.SELECT, query.getType());
        Assertions.assertEquals(List.of("orders", "customers"), names);
        Assertions.assertSame(names, query.getAllSelectEntitiesNames());
    }

    @Test
    public void resetClearsAllocatedListAndPreservesIdentity() {
        SQLQuery query = new SQLQuery(null, JOIN_QUERY);
        List<String> names = query.getAllSelectEntitiesNames();
        Assertions.assertEquals(SQLQueryType.SELECT, query.getType());
        Assertions.assertEquals(List.of("orders", "customers"), names);

        query.reset();
        Assertions.assertTrue(names.isEmpty());
        Assertions.assertSame(names, query.getAllSelectEntitiesNames());

        Assertions.assertEquals(SQLQueryType.SELECT, query.getType());
        Assertions.assertEquals(List.of("orders", "customers"), names);
    }

    @Test
    public void resetBeforeGetterStillReturnsEmptyList() {
        SQLQuery query = new SQLQuery(null, JOIN_QUERY);
        query.reset();

        List<String> names = query.getAllSelectEntitiesNames();
        Assertions.assertNotNull(names);
        Assertions.assertTrue(names.isEmpty());
        Assertions.assertSame(names, query.getAllSelectEntitiesNames());
    }

    @Test
    public void setTextClearsAllocatedListAndKeepsIdentity() {
        SQLQuery query = new SQLQuery(null, JOIN_QUERY);
        List<String> names = query.getAllSelectEntitiesNames();
        Assertions.assertEquals(SQLQueryType.SELECT, query.getType());
        Assertions.assertEquals(List.of("orders", "customers"), names);

        query.setText("SELECT 1");
        Assertions.assertTrue(names.isEmpty());
        Assertions.assertSame(names, query.getAllSelectEntitiesNames());
        Assertions.assertEquals(SQLQueryType.SELECT, query.getType());
        Assertions.assertTrue(names.isEmpty());
    }

    @Test
    public void copyConstructorStartsWithItsOwnEmptyList() {
        SQLQuery source = new SQLQuery(null, JOIN_QUERY);
        Assertions.assertEquals(SQLQueryType.SELECT, source.getType());
        Assertions.assertEquals(List.of("orders", "customers"), source.getAllSelectEntitiesNames());

        SQLQuery copy = new SQLQuery(null, source.getText(), source);
        List<String> copyNames = copy.getAllSelectEntitiesNames();
        Assertions.assertTrue(copyNames.isEmpty());
        Assertions.assertNotSame(source.getAllSelectEntitiesNames(), copyNames);
        Assertions.assertEquals(List.of("orders", "customers"), source.getAllSelectEntitiesNames());

        Assertions.assertEquals(SQLQueryType.SELECT, copy.getType());
        Assertions.assertEquals(List.of("orders", "customers"), copyNames);
    }
}
