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

import org.jkiss.dbeaver.model.DBPDataSource;
import org.jkiss.dbeaver.model.exec.DBCExecutionContext;
import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.StringWriter;
import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

public class SQLScriptContextNormalizeTest extends DBeaverUnitTest {

    private static final SQLDialect BRACKET_DIALECT = new BasicSQLDialect() {
        @Override
        public String[][] getIdentifierQuoteStrings() {
            return new String[][]{{"[", "]"}, {"\"", "\""}};
        }
    };

    @Test
    public void normalizedVariableNamesUseRootLocale() {
        Locale previousLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            SQLScriptContext context = new SQLScriptContext(null, () -> null, null, new StringWriter(), null);
            context.setVariable("id", "42");

            Assertions.assertTrue(context.hasVariable("ID"));
            Assertions.assertEquals("42", context.getVariable("id"));
            Assertions.assertEquals("42", context.getVariable("ID"));
        } finally {
            Locale.setDefault(previousLocale);
        }
    }

    @Test
    public void switchingDataSourcesReusesCachedNormalizedNames() throws Exception {
        DBCExecutionContext basicContext = mockExecutionContext(BasicSQLDialect.INSTANCE);
        DBCExecutionContext bracketContext = mockExecutionContext(BRACKET_DIALECT);
        AtomicReference<DBCExecutionContext> currentContext = new AtomicReference<>(bracketContext);
        SQLScriptContext context = new SQLScriptContext(null, currentContext::get, null, new StringWriter(), null);

        Field cacheField = SQLScriptContext.class.getDeclaredField("normalizedVarNameCache");
        cacheField.setAccessible(true);

        context.setVariable("[x]", "bracket-1");
        Object bracketCache = cacheField.get(context);
        Assertions.assertNotNull(bracketCache);
        Assertions.assertEquals("bracket-1", context.getVariable("[x]"));

        currentContext.set(basicContext);
        context.setVariable("[x]", "basic-1");
        Object basicCache = cacheField.get(context);
        Assertions.assertNotNull(basicCache);
        Assertions.assertNotSame(bracketCache, basicCache);
        Assertions.assertEquals("basic-1", context.getVariable("[x]"));

        for (int i = 0; i < 3; i++) {
            currentContext.set(bracketContext);
            Assertions.assertEquals("bracket-1", context.getVariable("[x]"));
            Assertions.assertSame(bracketCache, cacheField.get(context));

            currentContext.set(basicContext);
            Assertions.assertEquals("basic-1", context.getVariable("[x]"));
            Assertions.assertSame(basicCache, cacheField.get(context));
        }
    }

    @Test
    public void concurrentNormalizationRespectsCacheLimit() throws Exception {
        SQLScriptContext context = new SQLScriptContext(null, () -> null, null, new StringWriter(), null);
        int threads = 8;
        int perThread = 200;
        CountDownLatch start = new CountDownLatch(1);
        Thread[] workers = new Thread[threads];
        for (int t = 0; t < threads; t++) {
            final int threadIndex = t;
            workers[t] = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        context.getParameterDefaultValue("thread_" + threadIndex + "_var_" + i);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            workers[t].start();
        }
        start.countDown();
        for (Thread worker : workers) {
            worker.join();
        }

        Field cacheField = SQLScriptContext.class.getDeclaredField("normalizedVarNameCache");
        cacheField.setAccessible(true);
        Object cache = cacheField.get(context);
        Assertions.assertNotNull(cache);
        Field namesField = cache.getClass().getDeclaredField("names");
        namesField.setAccessible(true);
        Map<?, ?> names = (Map<?, ?>) namesField.get(cache);
        Assertions.assertEquals(256, names.size());
    }

    private static DBCExecutionContext mockExecutionContext(SQLDialect dialect) {
        DBPDataSource dataSource = Mockito.mock(DBPDataSource.class);
        Mockito.when(dataSource.getSQLDialect()).thenReturn(dialect);
        DBCExecutionContext executionContext = Mockito.mock(DBCExecutionContext.class);
        Mockito.when(executionContext.getDataSource()).thenReturn(dataSource);
        return executionContext;
    }
}
