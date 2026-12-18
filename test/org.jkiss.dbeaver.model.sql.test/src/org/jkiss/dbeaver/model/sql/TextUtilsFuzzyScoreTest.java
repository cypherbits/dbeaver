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

import org.jkiss.dbeaver.model.text.TextUtils;
import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Locale;

public class TextUtilsFuzzyScoreTest extends DBeaverUnitTest {

    private static final String[] TERMS = {
        "", "select", "SELECT", "Select", "customer_account", "Customer_Account", "caf\u00e9", "CAF\u00c9",
        "\u0130stanbul", "istanbul", "\u0131stanbul", "\u039f\u03a3", "\u03bf\u03c2", "a-b_c", "123"
    };
    private static final String[] QUERIES = {
        "", "s", "S", "cu", "CU", "cust", "CUST", "\u00e9", "\u00c9", "i", "I", "\u0130", "\u0131", "os", "OS", "_", "-"
    };
    private static final Locale[] LOCALES = {
        Locale.ENGLISH,
        Locale.ROOT,
        Locale.forLanguageTag("es-ES"),
        Locale.forLanguageTag("tr-TR"),
        Locale.forLanguageTag("az"),
        Locale.forLanguageTag("el"),
        Locale.forLanguageTag("lt"),
        Locale.GERMAN
    };

    @Test
    public void lowercaseVariantMatchesLocaleAwareFuzzyScore() {
        for (Locale locale : LOCALES) {
            for (String term : TERMS) {
                for (String query : QUERIES) {
                    int expected = TextUtils.fuzzyScore(term, query, locale);
                    int actual = TextUtils.fuzzyScoreLowerCase(term.toLowerCase(locale), query.toLowerCase(locale));
                    Assertions.assertEquals(expected, actual,
                        "term=" + term + " query=" + query + " locale=" + locale);
                }
            }
        }
    }

    @Test
    public void rejectsNullArguments() {
        IllegalArgumentException nullTerm = Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> TextUtils.fuzzyScoreLowerCase(null, "query"));
        Assertions.assertEquals("Strings must not be null", nullTerm.getMessage());

        IllegalArgumentException nullQuery = Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> TextUtils.fuzzyScoreLowerCase("term", null));
        Assertions.assertEquals("Strings must not be null", nullQuery.getMessage());
    }
}
