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
package org.jkiss.dbeaver.model.sql.completion;

import org.eclipse.jface.text.Document;
import org.jkiss.dbeaver.model.DBPDataSource;
import org.jkiss.dbeaver.model.DBPKeywordType;
import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.dbeaver.model.preferences.DBPPreferenceStore;
import org.jkiss.dbeaver.model.sql.SQLDialect;
import org.jkiss.dbeaver.model.sql.SQLSyntaxManager;
import org.jkiss.dbeaver.model.sql.parser.SQLWordPartDetector;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class SQLCompletionProposalBaseLazyTest extends DBeaverUnitTest {

    private DBPDataSource dataSource;
    private SQLDialect dialect;
    private SQLSyntaxManager syntaxManager;
    private SQLCompletionContext context;
    private SQLCompletionRequest request;
    private AtomicInteger unquotedCalls;

    @BeforeEach
    void setUp() {
        DBPPreferenceStore preferenceStore = Mockito.mock(DBPPreferenceStore.class);
        Mockito.when(preferenceStore.getString(Mockito.anyString())).thenReturn("");
        syntaxManager = new SQLSyntaxManager(preferenceStore);
        syntaxManager.init(BasicSQLDialect.INSTANCE, preferenceStore);

        unquotedCalls = new AtomicInteger();
        dialect = Mockito.mock(SQLDialect.class);
        Mockito.when(dialect.getStructSeparator()).thenReturn('.');
        Mockito.when(dialect.getIdentifierQuoteStrings()).thenReturn(BasicSQLDialect.INSTANCE.getIdentifierQuoteStrings());
        Mockito.when(dialect.isQuotedIdentifier(Mockito.anyString())).thenReturn(false);
        Mockito.when(dialect.getUnquotedIdentifier(Mockito.anyString())).thenAnswer(invocation -> {
            unquotedCalls.incrementAndGet();
            return invocation.getArgument(0);
        });
        dataSource = Mockito.mock(DBPDataSource.class);
        Mockito.when(dataSource.getSQLDialect()).thenReturn(dialect);
        context = Mockito.mock(SQLCompletionContext.class);
        Mockito.when(context.getDataSource()).thenReturn(dataSource);
        Mockito.when(context.getSyntaxManager()).thenReturn(syntaxManager);
        Mockito.when(context.isReplaceWords()).thenReturn(false);
        request = createRequest(context);
    }

    @Test
    void basePublicConstructorComputesReplacementFullEagerly() {
        EagerProposal proposal = new EagerProposal(request, "Public.Customer");

        Assertions.assertEquals(1, unquotedCalls.get());
        Assertions.assertEquals("public.customer", proposal.readProtectedFull());
        Assertions.assertEquals("public.customer", proposal.computeFull());
        Assertions.assertEquals(1, unquotedCalls.get());
    }

    @Test
    void lazyProposalDefersReplacementFullUntilFirstAccess() {
        LazyProposal proposal = new LazyProposal(request, "Public.Customer");

        Assertions.assertEquals(0, unquotedCalls.get());
        Assertions.assertNull(proposal.readProtectedFull());
        Assertions.assertEquals("public.customer", proposal.computeFull());
        Assertions.assertEquals(1, unquotedCalls.get());
        Assertions.assertEquals("public.customer", proposal.readProtectedFull());
        Assertions.assertEquals("public.customer", proposal.computeFull());
        Assertions.assertEquals(1, unquotedCalls.get());
    }

    @Test
    void subclassOfLazyProposalKeepsEagerReplacementFullDuringConstructor() {
        LazySubProposal proposal = new LazySubProposal(request, "Public.Customer");

        Assertions.assertEquals("public.customer", proposal.getFullInSetPosition());
        Assertions.assertEquals("public.customer", proposal.readProtectedFull());
        Assertions.assertEquals("public.customer", proposal.computeFull());
    }

    @Test
    void replacementFullIsVolatileAndConcurrentReadsReturnSameValue() throws Exception {
        Field field = SQLCompletionProposalBase.class.getDeclaredField("replacementFull");
        Assertions.assertTrue(Modifier.isVolatile(field.getModifiers()), "replacementFull must be volatile for safe lazy publication");

        SQLCompletionContext noDataSourceContext = Mockito.mock(SQLCompletionContext.class);
        Mockito.when(noDataSourceContext.getSyntaxManager()).thenReturn(syntaxManager);
        Mockito.when(noDataSourceContext.isReplaceWords()).thenReturn(false);
        LazyProposal proposal = new LazyProposal(createRequest(noDataSourceContext), "Public.Customer");

        int threadCount = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        AtomicReference<String> unexpected = new AtomicReference<>();
        for (int i = 0; i < threadCount; i++) {
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                    for (int j = 0; j < 500; j++) {
                        String full = proposal.computeFull();
                        if (!"Public.Customer".equals(full)) {
                            unexpected.compareAndSet(null, full);
                        }
                    }
                } catch (Throwable e) {
                    errors.add(e);
                }
            });
            threads.add(thread);
            thread.start();
        }
        start.countDown();
        for (Thread thread : threads) {
            thread.join();
        }

        Assertions.assertTrue(errors.isEmpty(), () -> "Concurrent reads failed: " + errors);
        Assertions.assertNull(unexpected.get(), () -> "Unexpected full value: " + unexpected.get());
        Assertions.assertEquals("Public.Customer", proposal.readProtectedFull());
    }

    private SQLCompletionRequest createRequest(SQLCompletionContext completionContext) {
        return new SQLCompletionRequest(completionContext, new Document("SELECT "), 7, null, false);
    }

    private static class EagerProposal extends SQLCompletionProposalBase {
        EagerProposal(SQLCompletionRequest request, String replacement) {
            super(request, replacement, replacement, replacement.length(), null, DBPKeywordType.OTHER,
                null, null, Collections.emptyMap());
        }

        String readProtectedFull() {
            return replacementFull;
        }

        String computeFull() {
            return getReplacementFull();
        }
    }

    private static class LazyProposal extends SQLCompletionProposalBase {
        LazyProposal(SQLCompletionRequest request, String replacement) {
            super(request, replacement, replacement, replacement.length(), null, DBPKeywordType.OTHER,
                null, null, Collections.emptyMap(), LazyProposal.class);
        }

        String readProtectedFull() {
            return replacementFull;
        }

        String computeFull() {
            return getReplacementFull();
        }
    }

    private static final class LazySubProposal extends LazyProposal {
        private String fullInSetPosition;
        private boolean setPositionSeen;

        LazySubProposal(SQLCompletionRequest request, String replacement) {
            super(request, replacement);
        }

        @Override
        protected void setPosition(SQLWordPartDetector wordDetector) {
            if (!setPositionSeen) {
                setPositionSeen = true;
                fullInSetPosition = replacementFull;
            }
            super.setPosition(wordDetector);
        }

        String getFullInSetPosition() {
            return fullInSetPosition;
        }
    }
}
