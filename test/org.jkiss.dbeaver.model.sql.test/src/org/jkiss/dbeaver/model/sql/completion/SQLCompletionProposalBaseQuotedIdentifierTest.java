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

import org.jkiss.dbeaver.model.DBPDataSource;
import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.dbeaver.model.sql.SQLDialect;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class SQLCompletionProposalBaseQuotedIdentifierTest extends DBeaverUnitTest {

    private static final Method CONTAINS_QUOTED_IDENTIFIER;

    static {
        try {
            CONTAINS_QUOTED_IDENTIFIER = SQLCompletionProposalBase.class.getDeclaredMethod(
                "containsQuotedIdentifier", DBPDataSource.class, String.class);
            CONTAINS_QUOTED_IDENTIFIER.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static boolean containsQuotedIdentifier(SQLDialect dialect, String string) throws Exception {
        DBPDataSource dataSource = Mockito.mock(DBPDataSource.class);
        Mockito.when(dataSource.getSQLDialect()).thenReturn(dialect);
        try {
            return (boolean) CONTAINS_QUOTED_IDENTIFIER.invoke(null, dataSource, string);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception cause) {
                throw cause;
            }
            throw e;
        }
    }

    @Test
    public void defaultDialectQuotedIdentifierDetection() throws Exception {
        Assertions.assertFalse(containsQuotedIdentifier(BasicSQLDialect.INSTANCE, "schema"));
        Assertions.assertFalse(containsQuotedIdentifier(BasicSQLDialect.INSTANCE, "\""));
        Assertions.assertFalse(containsQuotedIdentifier(BasicSQLDialect.INSTANCE, "\"unterminated"));
        Assertions.assertTrue(containsQuotedIdentifier(BasicSQLDialect.INSTANCE, "\"schema\""));
        Assertions.assertTrue(containsQuotedIdentifier(BasicSQLDialect.INSTANCE, "\"schema\".table"));
        Assertions.assertTrue(containsQuotedIdentifier(BasicSQLDialect.INSTANCE, "\"schema\".\"table\""));
    }

    @Test
    public void customDialectIsQuotedIdentifierOverrideIsHonored() throws Exception {
        SQLDialect dialect = new BasicSQLDialect() {
            @Override
            public boolean isQuotedIdentifier(String identifier) {
                return identifier.startsWith("CUSTOM:");
            }
        };
        Assertions.assertTrue(containsQuotedIdentifier(dialect, "CUSTOM:abc"));
        Assertions.assertTrue(containsQuotedIdentifier(dialect, "CUSTOM:\"x\""));
        Assertions.assertFalse(containsQuotedIdentifier(dialect, "\"abc\""));
        Assertions.assertFalse(containsQuotedIdentifier(dialect, "\"abc\".tail"));
        Assertions.assertFalse(containsQuotedIdentifier(dialect, "abc"));
    }

    @Test
    public void emptyQuoteStringsDoNotThrow() throws Exception {
        SQLDialect emptyClose = new BasicSQLDialect() {
            @Override
            public String[][] getIdentifierQuoteStrings() {
                return new String[][]{{"`", ""}};
            }
        };
        Assertions.assertFalse(containsQuotedIdentifier(emptyClose, "abc"));
        Assertions.assertTrue(containsQuotedIdentifier(emptyClose, "`abc"));

        SQLDialect emptyPair = new BasicSQLDialect() {
            @Override
            public String[][] getIdentifierQuoteStrings() {
                return new String[][]{{"", ""}};
            }
        };
        Assertions.assertTrue(containsQuotedIdentifier(emptyPair, ""));
        Assertions.assertTrue(containsQuotedIdentifier(emptyPair, "abc"));
    }
}
