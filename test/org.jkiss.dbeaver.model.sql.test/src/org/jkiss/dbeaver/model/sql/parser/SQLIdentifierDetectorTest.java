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

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.Region;
import org.jkiss.dbeaver.model.DBPDataSourceContainer;
import org.jkiss.dbeaver.model.impl.sql.BasicSQLDialect;
import org.jkiss.dbeaver.model.sql.SQLSyntaxManager;
import org.jkiss.dbeaver.runtime.DBWorkbench;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class SQLIdentifierDetectorTest extends DBeaverUnitTest {

    @Test
    public void extractsLongQualifiedIdentifierChainFromAnyPart() {
        SQLIdentifierDetector detector = createDetector();
        SQLRuleManager ruleManager = createRuleManager();
        int parts = 1024;
        StringBuilder chain = new StringBuilder(parts * 5);
        for (int i = 0; i < parts; i++) {
            if (i > 0) {
                chain.append('.');
            }
            chain.append('p').append(i);
        }
        String line = "SELECT " + chain + " FROM t";
        Document document = new Document(line);
        int chainStart = "SELECT ".length();
        int chainEnd = chainStart + chain.length();

        for (int part : new int[]{0, parts / 2, parts - 1}) {
            String partName = "p" + part;
            int partStart = line.indexOf(partName + (part == parts - 1 ? " FROM" : "."), chainStart);
            SQLIdentifierDetector.WordRegion region = detector.extractIdentifier(
                document, new Region(partStart + 1, 0), ruleManager);
            Assertions.assertEquals(chain.toString(), region.identifier);
            Assertions.assertEquals(partName, region.word);
            Assertions.assertEquals(chainStart, region.identStart);
            Assertions.assertEquals(chainEnd, region.identEnd);
            Assertions.assertEquals(partStart, region.wordStart);
            Assertions.assertEquals(partStart + partName.length(), region.wordEnd);
            Assertions.assertFalse(region.isEmpty());
        }
    }

    @Test
    public void preservesTokenConcatenationAcrossWhitespace() {
        SQLIdentifierDetector detector = createDetector();
        SQLRuleManager ruleManager = createRuleManager();
        String line = "SELECT sch . tab . col FROM sch.tab";
        Document document = new Document(line);
        int partStart = line.indexOf("col");
        SQLIdentifierDetector.WordRegion region = detector.extractIdentifier(
            document, new Region(partStart + 1, 0), ruleManager);
        Assertions.assertEquals("sch.tab.col", region.identifier);
        Assertions.assertEquals("col", region.word);
        Assertions.assertEquals(line.indexOf("sch"), region.identStart);
        Assertions.assertEquals(partStart + "col".length(), region.identEnd);
        Assertions.assertEquals(partStart, region.wordStart);
        Assertions.assertEquals(partStart + "col".length(), region.wordEnd);
    }

    private static SQLIdentifierDetector createDetector() {
        SQLSyntaxManager syntaxManager = new SQLSyntaxManager();
        syntaxManager.init(BasicSQLDialect.INSTANCE, DBWorkbench.getPlatform().getPreferenceStore());
        return new SQLIdentifierDetector(
            syntaxManager.getDialect(), syntaxManager.getStructSeparator(), syntaxManager.getIdentifierQuoteStrings());
    }

    private static SQLRuleManager createRuleManager() {
        SQLSyntaxManager syntaxManager = new SQLSyntaxManager();
        syntaxManager.init(BasicSQLDialect.INSTANCE, DBWorkbench.getPlatform().getPreferenceStore());
        SQLRuleManager ruleManager = new SQLRuleManager(syntaxManager);
        ruleManager.loadRules((DBPDataSourceContainer) null, false);
        return ruleManager;
    }
}
