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
package org.jkiss.dbeaver.model.sql.semantics.completion;

import org.jkiss.dbeaver.model.text.TextUtils;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Locale;

public class SQLQueryWordEntryTest extends DBeaverUnitTest {

    @Test
    public void nullFiltersReturnMaxValue() {
        SQLQueryWordEntry entry = new SQLQueryWordEntry(0, "Customer_Name");
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches((SQLQueryWordEntry) null, true));
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches((SQLQueryWordEntry) null, false));
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches((String) null, true));
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches((String) null, false));
        Assertions.assertEquals(Integer.MAX_VALUE,
            SQLQueryWordEntry.matches(entry.string, (SQLQueryWordEntry) null, true));
        Assertions.assertEquals(Integer.MAX_VALUE,
            SQLQueryWordEntry.matches(entry.string, (SQLQueryWordEntry) null, false));
        Assertions.assertEquals(Integer.MAX_VALUE,
            SQLQueryWordEntry.matches(entry.string, (String) null, true));
        Assertions.assertEquals(Integer.MAX_VALUE,
            SQLQueryWordEntry.matches(entry.string, (String) null, false));
    }

    @Test
    public void prefixMatchingKeepsUnchangedSemantics() {
        SQLQueryWordEntry entry = new SQLQueryWordEntry(0, "Customer_Name");
        SQLQueryWordEntry lowerFilter = new SQLQueryWordEntry(1, "cu");
        SQLQueryWordEntry upperFilter = new SQLQueryWordEntry(1, "CU");

        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches(lowerFilter, false));
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches(upperFilter, false));
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches("cu", false));
        Assertions.assertEquals(Integer.MAX_VALUE, entry.matches("customer", false));
        Assertions.assertEquals(0, entry.matches("Customer", false));
        Assertions.assertEquals(0, entry.matches("CU", false));
        Assertions.assertEquals(0, entry.matches("name", false));

        Assertions.assertEquals(Integer.MAX_VALUE,
            SQLQueryWordEntry.matches(entry.filterString, lowerFilter, false));
        Assertions.assertEquals(0,
            SQLQueryWordEntry.matches(entry.string, lowerFilter, false));
        Assertions.assertEquals(Integer.MAX_VALUE,
            SQLQueryWordEntry.matches(entry.filterString, "cu", false));
        Assertions.assertEquals(0,
            SQLQueryWordEntry.matches(entry.string, "cu", false));
        Assertions.assertEquals(0,
            SQLQueryWordEntry.matches(entry.filterString, "CU", false));
    }

    @Test
    public void searchInsideScoresLikeFuzzyScore() {
        Locale original = Locale.getDefault();
        try {
            Locale[] locales = {
                Locale.ENGLISH,
                Locale.forLanguageTag("tr-TR"),
                Locale.forLanguageTag("az"),
                Locale.forLanguageTag("el"),
                Locale.forLanguageTag("lt")
            };
            String[][] pairs = {
                {"Customer_Account", "cu"},
                {"Customer_Account", "CU"},
                {"Customer_Account", "acc"},
                {"Caf\u00e9_Table", "CAF\u00c9"},
                {"\u0130stanbul_Column", "\u0130ST"},
                {"istanbul_column", "IST"}
            };
            for (Locale locale : locales) {
                Locale.setDefault(locale);
                for (String[] pair : pairs) {
                    String string = pair[0];
                    String filter = pair[1];
                    SQLQueryWordEntry entry = new SQLQueryWordEntry(0, string);
                    int expected = TextUtils.fuzzyScore(string, filter);
                    Assertions.assertEquals(expected, entry.matches(filter, true),
                        "string=" + string + " filter=" + filter + " locale=" + locale);
                    Assertions.assertEquals(expected, entry.matches(filter.toLowerCase(locale), true),
                        "lowercase filter: string=" + string + " filter=" + filter + " locale=" + locale);
                    Assertions.assertEquals(expected,
                        SQLQueryWordEntry.matches(string, filter, true),
                        "static string filter: string=" + string + " filter=" + filter + " locale=" + locale);

                    SQLQueryWordEntry filterEntry = new SQLQueryWordEntry(0, filter);
                    Assertions.assertEquals(expected, entry.matches(filterEntry, true),
                        "entry filter: string=" + string + " filter=" + filter + " locale=" + locale);
                    Assertions.assertEquals(expected,
                        SQLQueryWordEntry.matches(string, filterEntry, true),
                        "static entry filter: string=" + string + " filter=" + filter + " locale=" + locale);
                }
            }
        } finally {
            Locale.setDefault(original);
        }
    }
}
