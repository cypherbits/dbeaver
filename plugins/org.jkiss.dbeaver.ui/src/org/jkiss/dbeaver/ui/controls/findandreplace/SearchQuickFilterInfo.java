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

import org.jkiss.code.NotNull;

import java.util.function.Predicate;
import java.util.regex.Pattern;

public class SearchQuickFilterInfo {

    // Keep this as private fields for debugging purposes
    @NotNull
    private final String text;
    private final boolean caseSensitive;
    private final boolean useRegex;
    private final boolean wholeWord;

    @NotNull
    private final Pattern pattern;
    @NotNull
    private final Predicate<String> predicate;
    private final boolean literalAscii;
    private final boolean literalRepeatedPrefix;

    public SearchQuickFilterInfo(@NotNull String text, boolean caseSensitive, boolean useRegex, boolean wholeWord) {
        this.text = text;
        this.caseSensitive = caseSensitive;
        this.useRegex = useRegex;
        this.wholeWord = wholeWord;

        int patternFlags = caseSensitive ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        String regex = useRegex ? text : Pattern.quote(text);

        if (!text.isEmpty()) {
            if (wholeWord) {
                if (Character.isLetterOrDigit(text.charAt(0))) {
                    regex = "\\b" + regex;
                }
                if (Character.isLetterOrDigit(text.charAt(text.length() - 1))) {
                    regex = regex + "\\b";
                }
            } else {
                regex += "";
            }
        }
        this.pattern = Pattern.compile(regex, patternFlags);
        this.predicate = this::stringMatch;
        // Plain ASCII literals can be matched without the regex engine. Non-ASCII values
        // still fall back to the pattern to preserve Unicode case-insensitive semantics.
        this.literalAscii = !useRegex && !wholeWord && isAscii(text);
        // A periodic literal prefix makes String.indexOf(String) rescan long prefixes at
        // every candidate occurrence, so use the last-character search in that case.
        this.literalRepeatedPrefix = literalAscii && hasOverlappingPrefix(text);
    }

    private static boolean isAscii(@NotNull String value) {
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) >= 128) {
                return false;
            }
        }
        return true;
    }

    private static char asciiLower(char c) {
        return c >= 'A' && c <= 'Z' ? (char) (c + ('a' - 'A')) : c;
    }

    /**
     * @return index of the ASCII case-insensitive match, -1 if there is no match,
     * or -2 if a non-ASCII character was involved and the regex must be used.
     */
    private static int asciiIgnoreCaseIndexOf(@NotNull String string, @NotNull String text) {
        int max = string.length() - text.length();
        for (int i = 0; i <= max; i++) {
            int j = 0;
            while (j < text.length()) {
                char left = string.charAt(i + j);
                char right = text.charAt(j);
                if (left >= 128 || right >= 128) {
                    return -2;
                }
                if (asciiLower(left) != asciiLower(right)) {
                    break;
                }
                j++;
            }
            if (j == text.length()) {
                return i;
            }
        }
        return -1;
    }

    private static boolean hasOverlappingPrefix(@NotNull String text) {
        // Ignore the last character because it is the one that rejects near-matches.
        int length = text.length() - 1;
        if (length < 2) {
            return false;
        }
        char first = text.charAt(0);
        for (int period = 1; period <= length / 2; period++) {
            if (text.charAt(period) == first
                    && text.regionMatches(0, text, period, length - period)) {
                return true;
            }
        }
        return false;
    }

    private static boolean literalContains(@NotNull String string, @NotNull String text) {
        int textLength = text.length();
        if (textLength == 0) {
            return true;
        }
        if (string.length() < textLength) {
            return false;
        }
        // Locate candidates by the last character first: String.indexOf(char) is much faster
        // than substring scanning on long values with near-matches at the end.
        char lastChar = text.charAt(textLength - 1);
        int lastOffset = textLength - 1;
        for (int index = string.indexOf(lastChar); index >= 0; index = string.indexOf(lastChar, index + 1)) {
            int start = index - lastOffset;
            if (start >= 0 && string.startsWith(text, start)) {
                return true;
            }
        }
        return false;
    }

    public boolean isCaseSensitive() {
        return this.caseSensitive;
    }

    public boolean isUseRegex() {
        return this.useRegex;
    }

    public boolean isWholeWord() {
        return this.wholeWord;
    }

    @NotNull
    public String getText() {
        return this.text;
    }

    @NotNull
    public Pattern getPattern() {
        return this.pattern;
    }

    @NotNull
    public Predicate<String> getPredicate() {
        return this.predicate;
    }

    public boolean stringMatch(@NotNull String string) {
        if (literalAscii) {
            if (caseSensitive) {
                return literalRepeatedPrefix ? literalContains(string, text) : string.contains(text);
            }
            int index = asciiIgnoreCaseIndexOf(string, text);
            if (index != -2) {
                return index >= 0;
            }
        }
        return this.pattern.matcher(string).find();
    }
}
