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
package org.jkiss.dbeaver.ui.controls.findandreplace;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.regex.PatternSyntaxException;

public class SearchQuickFilterInfoTest {

    private static void assertMatch(SearchQuickFilterInfo filter, String value, boolean expected) {
        Assertions.assertEquals(expected, filter.stringMatch(value), "stringMatch for [" + value + "]");
        Assertions.assertEquals(expected, filter.getPredicate().test(value), "predicate for [" + value + "]");
        Assertions.assertEquals(expected, filter.getPattern().matcher(value).find(), "pattern for [" + value + "]");
    }

    @Test
    public void literalCaseSensitive() {
        SearchQuickFilterInfo filter = new SearchQuickFilterInfo("Text", true, false, false);
        assertMatch(filter, "xxTextxx", true);
        assertMatch(filter, "Text", true);
        assertMatch(filter, "xxtextxx", false);
        assertMatch(filter, "Tex", false);
        assertMatch(filter, "", false);

        SearchQuickFilterInfo meta = new SearchQuickFilterInfo("a.b*?", true, false, false);
        assertMatch(meta, "xxa.b*?xx", true);
        assertMatch(meta, "axbxx", false);

        SearchQuickFilterInfo nonAsciiInput = new SearchQuickFilterInfo("abc", true, false, false);
        assertMatch(nonAsciiInput, "\u00e9abc", true);
        assertMatch(nonAsciiInput, "\u00e9ABC", false);

        SearchQuickFilterInfo longerThanValue = new SearchQuickFilterInfo("longliteral", true, false, false);
        assertMatch(longerThanValue, "short", false);

        SearchQuickFilterInfo repeatedLastChar = new SearchQuickFilterInfo("aaa", true, false, false);
        assertMatch(repeatedLastChar, "aaaa", true);
        assertMatch(repeatedLastChar, "aa", false);

        SearchQuickFilterInfo empty = new SearchQuickFilterInfo("", true, false, false);
        assertMatch(empty, "", true);
        assertMatch(empty, "anything", true);
    }

    @Test
    public void literalCaseInsensitiveAscii() {
        SearchQuickFilterInfo filter = new SearchQuickFilterInfo("user", false, false, false);
        assertMatch(filter, "USER", true);
        assertMatch(filter, "xxUsErxx", true);
        assertMatch(filter, "us er", false);
        assertMatch(filter, "", false);

        SearchQuickFilterInfo nonAsciiInput = new SearchQuickFilterInfo("user", false, false, false);
        assertMatch(nonAsciiInput, "\u00e9user", true);
        assertMatch(nonAsciiInput, "\u00e9USER", true);
        assertMatch(nonAsciiInput, "\u00e9usEr", true);
        assertMatch(nonAsciiInput, "\u00e9us er", false);

        SearchQuickFilterInfo empty = new SearchQuickFilterInfo("", false, false, false);
        assertMatch(empty, "", true);
        assertMatch(empty, "anything", true);
    }

    @Test
    public void literalCaseInsensitiveUnicodeFallback() {
        assertMatch(new SearchQuickFilterInfo("k", false, false, false), "\u212a", true);
        assertMatch(new SearchQuickFilterInfo("s", false, false, false), "\u017f", true);
        assertMatch(new SearchQuickFilterInfo("\u00e9", false, false, false), "\u00c9", true);
        assertMatch(new SearchQuickFilterInfo("\u03c3", false, false, false), "\u03a3", true);
    }

    @Test
    public void literalWorstCaseLastCharacterNearMatch() {
        String token = "aaaaaaaaaaaaaaaaaaac";
        SearchQuickFilterInfo filter = new SearchQuickFilterInfo(token, true, false, false);
        StringBuilder nearMatch = new StringBuilder();
        nearMatch.append("a".repeat(240)).append("B b");
        assertMatch(filter, nearMatch.toString(), false);
        assertMatch(filter, nearMatch.append(token).toString(), true);

        StringBuilder upperCaseNearMatch = new StringBuilder();
        upperCaseNearMatch.append("a".repeat(230)).append(token.toUpperCase(Locale.ROOT));
        assertMatch(filter, upperCaseNearMatch.toString(), false);

        String alternatingToken = "abababababababababac";
        SearchQuickFilterInfo alternatingFilter = new SearchQuickFilterInfo(alternatingToken, true, false, false);
        StringBuilder alternatingNearMatch = new StringBuilder("ab".repeat(120)).append("x");
        assertMatch(alternatingFilter, alternatingNearMatch.toString(), false);
        assertMatch(alternatingFilter, alternatingNearMatch.append(alternatingToken).toString(), true);
    }

    @Test
    public void wholeWord() {
        SearchQuickFilterInfo filter = new SearchQuickFilterInfo("order", false, false, true);
        assertMatch(filter, "an order here", true);
        assertMatch(filter, "reorder", false);
        assertMatch(filter, "order_id", false);
        assertMatch(filter, "order.", true);
        assertMatch(filter, "ORDER", true);

        SearchQuickFilterInfo caseSensitive = new SearchQuickFilterInfo("Order", true, false, true);
        assertMatch(caseSensitive, "an Order here", true);
        assertMatch(caseSensitive, "an order here", false);
    }

    @Test
    public void regexMode() {
        SearchQuickFilterInfo filter = new SearchQuickFilterInfo("cust.*mer", false, true, false);
        assertMatch(filter, "CUSTOMER", true);
        assertMatch(filter, "prefix customer suffix", true);
        assertMatch(filter, "cust", false);

        SearchQuickFilterInfo caseSensitive = new SearchQuickFilterInfo("a+b", true, true, false);
        assertMatch(caseSensitive, "xxaabxx", true);
        assertMatch(caseSensitive, "xxAAbxx", false);

        Assertions.assertThrows(
            PatternSyntaxException.class,
            () -> new SearchQuickFilterInfo("[", true, true, false)
        );
    }
}
