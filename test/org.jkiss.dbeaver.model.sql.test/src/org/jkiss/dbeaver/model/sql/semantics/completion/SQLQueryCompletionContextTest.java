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

import org.jkiss.junit.DBeaverUnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class SQLQueryCompletionContextTest extends DBeaverUnitTest {

    private static final int REQUEST_OFFSET = 50;

    @Test
    public void keywordCompletionsWithoutFilterKeepInsertionOrder() throws Exception {
        Set<String> keywords = new LinkedHashSet<>(List.of("WHERE", "SELECT", "FROM"));
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(keywords, null, false);

        Assertions.assertEquals(1, results.size());
        SQLQueryCompletionSet set = results.get(0);
        Assertions.assertEquals(REQUEST_OFFSET, set.getReplacementPosition());
        Assertions.assertEquals(0, set.getReplacementLength());
        Assertions.assertEquals(List.of("WHERE", "SELECT", "FROM"), itemTexts(set));
        for (SQLQueryCompletionItem item : set.getItems()) {
            Assertions.assertEquals(SQLQueryCompletionItemKind.RESERVED, item.getKind());
            Assertions.assertEquals(Integer.MAX_VALUE, item.getScore());
            Assertions.assertEquals(-1, item.getFilterInfo().offset);
        }
    }

    @Test
    public void keywordCompletionsWithEmptyFilterKeepAllKeywordsInOrder() throws Exception {
        Set<String> keywords = new LinkedHashSet<>(List.of("DELETE", "SELECT", "WHERE"));
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(
            keywords, new SQLQueryWordEntry(0, ""), false
        );

        Assertions.assertEquals(1, results.size());
        Assertions.assertEquals(List.of("DELETE", "SELECT", "WHERE"), itemTexts(results.get(0)));
    }

    @Test
    public void keywordCompletionsWithSingleMatchUseFilterReplacementRange() throws Exception {
        Set<String> keywords = new LinkedHashSet<>(List.of("WHERE", "SELECT", "FROM"));
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(
            keywords, new SQLQueryWordEntry(3, "sel"), false
        );

        Assertions.assertEquals(1, results.size());
        SQLQueryCompletionSet set = results.get(0);
        Assertions.assertEquals(3, set.getReplacementPosition());
        Assertions.assertEquals(REQUEST_OFFSET - 3, set.getReplacementLength());
        Assertions.assertEquals(List.of("SELECT"), itemTexts(set));
        SQLQueryCompletionItem item = set.getItems().iterator().next();
        Assertions.assertEquals("select", item.getFilterInfo().filterString);
        Assertions.assertEquals(3, item.getFilterInfo().offset);
    }

    @Test
    public void keywordCompletionsWithMultipleMatchesKeepInsertionOrder() throws Exception {
        Set<String> keywords = new LinkedHashSet<>(List.of("WHERE", "SELECT", "SET", "FROM"));
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(
            keywords, new SQLQueryWordEntry(0, "s"), false
        );

        Assertions.assertEquals(1, results.size());
        Assertions.assertEquals(List.of("SELECT", "SET"), itemTexts(results.get(0)));
    }

    @Test
    public void keywordCompletionsWithInsideSearchKeepInsertionOrder() throws Exception {
        Set<String> keywords = new LinkedHashSet<>(List.of("CAT", "DOG", "BAT"));
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(
            keywords, new SQLQueryWordEntry(0, "a"), true
        );

        Assertions.assertEquals(1, results.size());
        Assertions.assertEquals(List.of("CAT", "BAT"), itemTexts(results.get(0)));
    }

    @Test
    public void keywordCompletionsWithoutMatchesReturnEmptySet() throws Exception {
        Set<String> keywords = new LinkedHashSet<>(List.of("WHERE", "SELECT", "FROM"));
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(
            keywords, new SQLQueryWordEntry(0, "zzz"), false
        );

        Assertions.assertEquals(1, results.size());
        SQLQueryCompletionSet set = results.get(0);
        Assertions.assertEquals(0, set.getReplacementPosition());
        Assertions.assertEquals(REQUEST_OFFSET, set.getReplacementLength());
        Assertions.assertTrue(set.getItems().isEmpty());
    }

    @Test
    public void keywordCompletionsWithEmptyKeywordsReturnEmptySet() throws Exception {
        List<SQLQueryCompletionSet> results = prepareKeywordCompletions(Set.of(), null, false);

        Assertions.assertEquals(1, results.size());
        SQLQueryCompletionSet set = results.get(0);
        Assertions.assertEquals(REQUEST_OFFSET, set.getReplacementPosition());
        Assertions.assertEquals(0, set.getReplacementLength());
        Assertions.assertTrue(set.getItems().isEmpty());
    }

    private static List<String> itemTexts(SQLQueryCompletionSet set) {
        return set.getItems().stream().map(item -> item.getFilterInfo().string).toList();
    }

    private static List<SQLQueryCompletionSet> prepareKeywordCompletions(
        Set<String> keywords,
        SQLQueryWordEntry filter,
        boolean searchInsideWords
    ) throws Exception {
        SQLQueryCompletionContext context = SQLQueryCompletionContext.prepareEmpty(0, REQUEST_OFFSET);
        if (searchInsideWords) {
            Field searchInsideWordsField = SQLQueryCompletionContext.class.getDeclaredField("searchInsideWords");
            searchInsideWordsField.setAccessible(true);
            searchInsideWordsField.setBoolean(context, true);
        }
        Method method = SQLQueryCompletionContext.class.getDeclaredMethod(
            "prepareKeywordCompletions", Set.class, SQLQueryWordEntry.class, List.class
        );
        method.setAccessible(true);
        List<SQLQueryCompletionSet> results = new ArrayList<>();
        method.invoke(context, keywords, filter, results);
        return results;
    }
}
