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

import org.jkiss.dbeaver.DBException;
import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.dbeaver.model.runtime.VoidProgressMonitor;
import org.jkiss.dbeaver.model.sql.SQLSyntaxManager;
import org.jkiss.dbeaver.model.stm.STMTreeNode;
import org.jkiss.dbeaver.runtime.DBWorkbench;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class SQLQueryRecognitionContextTest extends DBeaverUnitTest {

    @Test
    public void emptyContextReturnsMutableSnapshotsAndDefersBackingDequeAllocation() throws Exception {
        SQLQueryRecognitionContext context = createContext();
        Field problemsField = getProblemsField();
        Assertions.assertNull(problemsField.get(context), "problems deque should be allocated lazily");

        List<SQLQueryRecognitionProblemInfo> first = context.getProblems();
        List<SQLQueryRecognitionProblemInfo> second = context.getProblems();
        Assertions.assertEquals(ArrayList.class, first.getClass());
        Assertions.assertTrue(first.isEmpty());
        Assertions.assertNotSame(first, second);
        Assertions.assertNull(problemsField.get(context), "getProblems() must not allocate the deque");

        STMTreeNode node = parseNode(context);
        first.add(new SQLQueryRecognitionProblemInfo(
            SQLQueryRecognitionProblemInfo.Severity.WARNING, node, null, "injected", null));
        Assertions.assertTrue(context.getProblems().isEmpty(), "returned snapshot must be independent");

        context.appendWarning(node, "real");
        List<SQLQueryRecognitionProblemInfo> problems = context.getProblems();
        Assertions.assertEquals(1, problems.size());
        Assertions.assertEquals("real", problems.get(0).getMessage());
        Assertions.assertInstanceOf(ArrayDeque.class, problemsField.get(context));
    }

    @Test
    public void registersProblemsInOrderAndEnforcesPerQueryLimit() {
        SQLQueryRecognitionContext context = createContext();
        STMTreeNode node = parseNode(context);
        SQLQuerySymbolEntry symbol = new SQLQuerySymbolEntry(node, "sym", "sym", null);
        DBException exception = new DBException("db-error");

        context.appendWarning(symbol, "w0");
        context.appendError(node, "e1", exception);
        context.setTreatErrorAsWarnings(true);
        context.appendError(node, "ew2");
        context.setTreatErrorAsWarnings(false);

        List<SQLQueryRecognitionProblemInfo> problems = context.getProblems();
        Assertions.assertEquals(3, problems.size());
        Assertions.assertEquals(SQLQueryRecognitionProblemInfo.Severity.WARNING, problems.get(0).getSeverity());
        Assertions.assertEquals("w0", problems.get(0).getMessage());
        Assertions.assertEquals(SQLQueryRecognitionProblemInfo.Severity.ERROR, problems.get(1).getSeverity());
        Assertions.assertEquals("e1", problems.get(1).getMessage());
        Assertions.assertEquals("db-error\n", problems.get(1).getExceptionMessage());
        Assertions.assertEquals(SQLQueryRecognitionProblemInfo.Severity.WARNING, problems.get(2).getSeverity());
        Assertions.assertEquals("ew2", problems.get(2).getMessage());

        context.reset();
        for (int i = 0; i < SQLQueryRecognitionProblemInfo.PER_QUERY_LIMIT + 10; i++) {
            context.appendWarning(node, "m" + i);
        }
        problems = context.getProblems();
        Assertions.assertEquals(SQLQueryRecognitionProblemInfo.PER_QUERY_LIMIT, problems.size());
        for (int i = 0; i < SQLQueryRecognitionProblemInfo.PER_QUERY_LIMIT; i++) {
            Assertions.assertEquals("m" + i, problems.get(i).getMessage());
        }
        context.appendWarning(node, "after-limit");
        Assertions.assertEquals(SQLQueryRecognitionProblemInfo.PER_QUERY_LIMIT, context.getProblems().size());
    }

    @Test
    public void resetReusesBackingDequeAndAllowsReuse() throws Exception {
        SQLQueryRecognitionContext context = createContext();
        STMTreeNode node = parseNode(context);
        Field problemsField = getProblemsField();

        context.reset();
        Assertions.assertNull(problemsField.get(context), "reset on empty context must not allocate the deque");

        for (int i = 0; i < SQLQueryRecognitionProblemInfo.PER_QUERY_LIMIT; i++) {
            context.appendWarning(node, "m" + i);
        }
        Object saturatedDeque = problemsField.get(context);
        Assertions.assertInstanceOf(ArrayDeque.class, saturatedDeque);
        context.reset();
        Assertions.assertTrue(context.getProblems().isEmpty());
        Assertions.assertSame(saturatedDeque, problemsField.get(context), "reset should retain the deque for reuse");

        context.appendWarning(node, "fresh");
        List<SQLQueryRecognitionProblemInfo> problems = context.getProblems();
        Assertions.assertEquals(1, problems.size());
        Assertions.assertEquals("fresh", problems.get(0).getMessage());
        context.reset();
        Assertions.assertTrue(context.getProblems().isEmpty());
    }

    private static Field getProblemsField() throws NoSuchFieldException {
        Field field = SQLQueryRecognitionContext.class.getDeclaredField("problems");
        field.setAccessible(true);
        return field;
    }

    private static STMTreeNode parseNode(SQLQueryRecognitionContext context) {
        var model = SQLQueryModelRecognizer.recognizeQuery(context, "SELECT 1");
        Assertions.assertNotNull(model);
        return model.getSyntaxNode();
    }

    private static SQLQueryRecognitionContext createContext() {
        SQLSyntaxManager syntax = new SQLSyntaxManager();
        syntax.init(BasicSQLDialect.INSTANCE, DBWorkbench.getPlatform().getPreferenceStore());
        return new SQLQueryRecognitionContext(
            new VoidProgressMonitor(), null, false, false, syntax, BasicSQLDialect.INSTANCE);
    }
}
