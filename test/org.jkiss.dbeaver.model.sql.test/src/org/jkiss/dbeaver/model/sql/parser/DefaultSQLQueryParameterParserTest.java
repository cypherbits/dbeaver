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
package org.jkiss.dbeaver.model.sql.parser;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.Document;
import org.jkiss.dbeaver.ModelPreferences;
import org.jkiss.dbeaver.model.DBPDataSource;
import org.jkiss.dbeaver.model.impl.preferences.SimplePreferenceStore;
import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.dbeaver.model.sql.SQLDialect;
import org.jkiss.dbeaver.model.sql.SQLQueryParameter;
import org.jkiss.dbeaver.model.sql.SQLSyntaxManager;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

public class DefaultSQLQueryParameterParserTest extends DBeaverUnitTest {

    @Test
    public void skipsScannerWhenNoCandidates() {
        String query = "SELECT column_name FROM table_name WHERE id = 1";
        Fixture fixture = createFixture(query, true, true, false);

        List<SQLQueryParameter> parameters =
            new DefaultSQLQueryParameterParser(fixture.context, 0, query.length()).parseParametersAndVariables();

        Assertions.assertNull(parameters);
        Assertions.assertEquals(query.length(), fixture.document.preScanReads);
        Assertions.assertEquals(query.length(), fixture.document.totalReads);
    }

    @Test
    public void stopsPreScanAtFirstMarkerWhenVariablesDisabled() {
        String query = "SELECT :a, " + "column_name, ".repeat(100) + "1 FROM t";
        Fixture fixture = createFixture(query, true, false, false);

        List<SQLQueryParameter> parameters =
            new DefaultSQLQueryParameterParser(fixture.context, 0, query.length()).parseParametersAndVariables();

        Assertions.assertNotNull(parameters);
        Assertions.assertEquals(List.of("a"), parameters.stream().map(SQLQueryParameter::getName).toList());
        Assertions.assertEquals(query.indexOf(':') + 1, fixture.document.preScanReads);
        Assertions.assertTrue(fixture.document.totalReads > fixture.document.preScanReads);
    }

    @Test
    public void parsesMarkersWhenVariablesDisabled() {
        String query = "SELECT ?, :a, :b FROM t";
        Fixture fixture = createFixture(query, true, false, true);

        List<SQLQueryParameter> parameters =
            new DefaultSQLQueryParameterParser(fixture.context, 0, query.length()).parseParametersAndVariables();

        Assertions.assertNotNull(parameters);
        Assertions.assertEquals(List.of("?", "a", "b"), parameters.stream().map(SQLQueryParameter::getName).toList());
        Assertions.assertTrue(fixture.document.totalReads > fixture.document.preScanReads);
    }

    @Test
    public void parsesVariablesWhenParametersDisabled() {
        String query = "SELECT '${value}', {{other}} FROM t";
        Fixture fixture = createFixture(query, false, true, false);

        List<SQLQueryParameter> parameters =
            new DefaultSQLQueryParameterParser(fixture.context, 0, query.length()).parseParametersAndVariables();

        Assertions.assertNotNull(parameters);
        Assertions.assertEquals(List.of("value", "other"), parameters.stream().map(SQLQueryParameter::getName).toList());
        Assertions.assertEquals(query.indexOf('$') + 1, fixture.document.preScanReads);
        Assertions.assertEquals(fixture.document.preScanReads, fixture.document.totalReads);
    }

    private static Fixture createFixture(String query, boolean parametersEnabled, boolean variablesEnabled, boolean anonymousEnabled) {
        TestPreferences prefs = new TestPreferences(parametersEnabled, variablesEnabled, anonymousEnabled);
        CountingDocument document = new CountingDocument(query);
        SQLSyntaxManager syntaxManager = new SQLSyntaxManager(prefs);
        syntaxManager.init(BasicSQLDialect.INSTANCE, prefs);
        SQLRuleManager ruleManager = new SQLRuleManager(syntaxManager);
        ruleManager.loadRules();
        SQLParserContext context = new SQLParserContext((DBPDataSource) null, syntaxManager, ruleManager, document) {
            @Override
            public SQLDialect getDialect() {
                return BasicSQLDialect.INSTANCE;
            }
        };
        context.setPreferenceStore(prefs);
        return new Fixture(context, document);
    }

    private static final class TestPreferences extends SimplePreferenceStore {
        TestPreferences(boolean parametersEnabled, boolean variablesEnabled, boolean anonymousEnabled) {
            setValue(ModelPreferences.SCRIPT_IGNORE_NATIVE_DELIMITER, false);
            setValue(ModelPreferences.SCRIPT_STATEMENT_DELIMITER, ";");
            setValue(ModelPreferences.SQL_PARAMETERS_ENABLED, parametersEnabled);
            setValue(ModelPreferences.SQL_PARAMETERS_IN_EMBEDDED_CODE_ENABLED, false);
            setValue(ModelPreferences.SQL_ANONYMOUS_PARAMETERS_ENABLED, anonymousEnabled);
            setValue(ModelPreferences.SQL_ANONYMOUS_PARAMETERS_MARK, "?");
            setValue(ModelPreferences.SQL_NAMED_PARAMETERS_PREFIX, ":");
            setValue(ModelPreferences.SQL_VARIABLES_ENABLED, variablesEnabled);
            setValue(ModelPreferences.SQL_CONTROL_COMMAND_PREFIX, "@");
            setValue(ModelPreferences.QUERY_REMOVE_TRAILING_DELIMITER, false);
        }

        @Override
        public void save() {
        }
    }

    private static final class CountingDocument extends Document {
        private long totalReads;
        private long preScanReads;
        private int expectedNextPos;
        private boolean scannerStarted;

        CountingDocument(String text) {
            super(text);
        }

        @Override
        public char getChar(int pos) throws BadLocationException {
            totalReads++;
            // Pre-scan reads the range sequentially from queryOffset; the scanner then restarts from queryOffset.
            if (!scannerStarted) {
                if (pos == expectedNextPos) {
                    expectedNextPos++;
                    preScanReads++;
                } else {
                    scannerStarted = true;
                }
            }
            return super.getChar(pos);
        }
    }

    private record Fixture(SQLParserContext context, CountingDocument document) {
    }
}
