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

import org.antlr.v4.runtime.CommonToken;
import org.antlr.v4.runtime.misc.Interval;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.model.stm.STMTreeTermNode;
import org.jkiss.dbeaver.model.stm.STMTreeNode;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

public class SQLQueryLexicalScopeTest extends DBeaverUnitTest {

    private static STMTreeTermNode node(int start, int stop) {
        CommonToken token = new CommonToken(1);
        token.setStartIndex(start);
        token.setStopIndex(stop);
        return new STMTreeTermNode(token);
    }

    private static SQLQuerySymbolEntry item(int start, int stop) {
        return new SQLQuerySymbolEntry(node(start, stop), "name", "name", null);
    }

    private static SQLQueryLexicalScopeItem item(@Nullable STMTreeNode node) {
        return new SQLQueryLexicalScopeItem(node) {
            @Nullable
            @Override
            public SQLQuerySymbolClass getSymbolClass() {
                return null;
            }
        };
    }

    private static void assertInterval(int a, int b, Interval interval) {
        Assertions.assertEquals(a, interval.a);
        Assertions.assertEquals(b, interval.b);
    }

    @Test
    void emptyScopeUsesFullRangeIntervalAndCachesIt() {
        for (SQLQueryLexicalScope scope : new SQLQueryLexicalScope[] {
            new SQLQueryLexicalScope(),
            new SQLQueryLexicalScope(0)
        }) {
            Interval first = scope.getInterval();
            assertInterval(0, Integer.MAX_VALUE, first);
            Assertions.assertSame(first, scope.getInterval());
        }
    }

    @Test
    void singleItemOrNodeInterval() {
        SQLQueryLexicalScope itemScope = new SQLQueryLexicalScope();
        itemScope.registerItem(item(5, 10));
        assertInterval(5, 16, itemScope.getInterval());

        SQLQueryLexicalScope nodeScope = new SQLQueryLexicalScope();
        nodeScope.registerSyntaxNode(node(5, 10));
        assertInterval(5, 16, nodeScope.getInterval());

        SQLQueryLexicalScope zeroScope = new SQLQueryLexicalScope();
        zeroScope.registerItem(item(0, 0));
        assertInterval(0, 1, zeroScope.getInterval());
    }

    @Test
    void mixedItemsAndSyntaxNodesCoverBothLists() {
        SQLQueryLexicalScope scope = new SQLQueryLexicalScope();
        scope.registerItem(item(5, 10));
        scope.registerItem(item(20, 25));
        scope.registerSyntaxNode(node(8, 30));
        scope.registerSyntaxNode(node(2, 4));
        assertInterval(2, 53, scope.getInterval());
    }

    @Test
    void extremeSentinelsAndOverflowArePreserved() {
        SQLQueryLexicalScope maxSame = new SQLQueryLexicalScope();
        maxSame.registerItem(item(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertInterval(Integer.MAX_VALUE, Integer.MIN_VALUE, maxSame.getInterval());

        SQLQueryLexicalScope minStop = new SQLQueryLexicalScope();
        minStop.registerItem(item(0, Integer.MIN_VALUE));
        assertInterval(0, Integer.MIN_VALUE, minStop.getInterval());

        SQLQueryLexicalScope positiveOverflow = new SQLQueryLexicalScope();
        positiveOverflow.registerItem(item(0, Integer.MAX_VALUE));
        assertInterval(0, -1, positiveOverflow.getInterval());

        SQLQueryLexicalScope extremesOrder = new SQLQueryLexicalScope();
        extremesOrder.registerItem(item(Integer.MAX_VALUE, Integer.MAX_VALUE - 1));
        extremesOrder.registerItem(item(0, Integer.MIN_VALUE));
        assertInterval(0, Integer.MAX_VALUE - 1, extremesOrder.getInterval());
    }

    @Test
    void intervalIsCachedAndCanBeOverridden() {
        SQLQueryLexicalScope scope = new SQLQueryLexicalScope();
        scope.registerItem(item(5, 10));
        Interval computed = scope.getInterval();
        assertInterval(5, 16, computed);

        scope.registerItem(item(1, 2));
        Assertions.assertSame(computed, scope.getInterval());

        scope.setInterval(Interval.of(123, 456));
        assertInterval(123, 456, scope.getInterval());
    }

    @Test
    void invalidInputsThrowTheSameExceptions() throws Exception {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new SQLQueryLexicalScope(-1));

        SQLQueryLexicalScope nullItem = new SQLQueryLexicalScope();
        nullItem.registerItem(item(1, 2));
        nullItem.registerItem(null);
        Assertions.assertThrows(NullPointerException.class, nullItem::getInterval);

        SQLQueryLexicalScope nullSyntaxNode = new SQLQueryLexicalScope();
        nullSyntaxNode.registerSyntaxNode(node(1, 2));
        nullSyntaxNode.registerSyntaxNode(null);
        Assertions.assertThrows(NullPointerException.class, nullSyntaxNode::getInterval);

        SQLQueryLexicalScope nullItemNode = new SQLQueryLexicalScope();
        nullItemNode.registerItem(item((STMTreeNode) null));
        Assertions.assertThrows(NullPointerException.class, nullItemNode::getInterval);

        for (String fieldName : new String[] {"items", "syntaxNodes"}) {
            SQLQueryLexicalScope scope = new SQLQueryLexicalScope();
            scope.registerItem(item(5, 10));
            scope.registerSyntaxNode(node(5, 10));
            Field field = SQLQueryLexicalScope.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(scope, null);
            Assertions.assertThrows(NullPointerException.class, scope::getInterval, fieldName);
        }
    }
}
