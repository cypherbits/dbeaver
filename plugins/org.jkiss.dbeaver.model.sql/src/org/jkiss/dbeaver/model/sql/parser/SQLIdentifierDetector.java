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
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.jkiss.code.NotNull;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.model.sql.SQLDialect;
import org.jkiss.dbeaver.model.sql.SQLUtils;
import org.jkiss.dbeaver.model.sql.analyzer.TableReferencesAnalyzer;
import org.jkiss.dbeaver.model.text.parser.TPRuleBasedScanner;
import org.jkiss.dbeaver.model.text.parser.TPToken;
import org.jkiss.dbeaver.model.text.parser.TPTokenAbstract;
import org.jkiss.dbeaver.model.text.parser.TPWordDetector;

import java.util.Arrays;

/**
 * Determines whether a given character is valid as part of an SQL identifier.
 */
public class SQLIdentifierDetector extends TPWordDetector {
    protected SQLDialect dialect;
    private final char structSeparator;
    @NotNull
    private final String[][] quoteStrings;
    private final String[][] stringQuoteStrings;

    public SQLIdentifierDetector(SQLDialect dialect) {
        this(dialect, dialect.getStructSeparator(), dialect.getIdentifierQuoteStrings());
    }

    public SQLIdentifierDetector(SQLDialect dialect, char structSeparator, @Nullable String[][] quoteStrings) {
        this.dialect = dialect;
        this.structSeparator = structSeparator;
        this.quoteStrings = quoteStrings != null ? quoteStrings : new String[0][];
        this.stringQuoteStrings = dialect == null ? new String[][] {{ "'", "'"}} : dialect.getStringQuoteStrings();
    }

    protected boolean isQuote(char c) {
        for (String[] quoteString : quoteStrings) {
            if (quoteString[0].indexOf(c) != -1 || quoteString[1].indexOf(c) != -1) {
                return true;
            }
        }
        return false;
    }

    protected boolean isStringQuote(char c) {
        for (String[] stringQuoteString : stringQuoteStrings) {
            if (stringQuoteString[0].indexOf(c) != -1 || stringQuoteString[1].indexOf(c) != -1) {
                return true;
            }
        }
        return false;
    }

    public char getStructSeparator() {
        return structSeparator;
    }

    public boolean containsSeparator(String identifier) {
        return identifier.indexOf(structSeparator) != -1;
    }

    public String[] splitIdentifier(String identifier) {
        return SQLUtils.splitFullIdentifier(identifier, String.valueOf(structSeparator), quoteStrings, true);
    }

    @Override
    public boolean isWordStart(char c) {
        return super.isWordStart(c) || dialect.validIdentifierStart(c);
    }

    @Override
    public boolean isWordPart(char c) {
        return super.isWordPart(c) || isQuote(c) || structSeparator == c || dialect.validIdentifierPart(c, true);
    }

    public boolean isPlainWordPart(char c) {
        return super.isWordPart(c) || dialect.validIdentifierPart(c, false);
    }

    public boolean isQuoted(String token) {
        for (String[] quoteString : quoteStrings) {
            if (quoteString[0] != null && token.startsWith(quoteString[0])) {
                return true;
            }
        }
        return false;
    }

    public String removeQuotes(String name) {
        // Remove leading (and trailing) quotes if any
        for (String[] quoteString : quoteStrings) {
            if (name.startsWith(quoteString[0])) {
                name = name.substring(quoteString[0].length());
            }
            if (name.endsWith(quoteString[1])) {
                name = name.substring(0, name.length() - quoteString[0].length());
            }
        }

        return name;
    }


    @NotNull
    private WordRegion detectIdentifier(@NotNull IDocument document, @NotNull IRegion region) {
        final WordRegion id = new WordRegion(region.getOffset());
        int docLength = document.getLength();

        try {
            if (!isPlainWordPart(document.getChar(region.getOffset()))) {
                return id;
            }
            while (id.identStart >= 0) {
                char ch = document.getChar(id.identStart);
                if (!isWordPart(ch)) {
                    break;
                }
                if (id.wordStart < 0 && !isPlainWordPart(ch)) {
                    id.wordStart = id.identStart + 1;
                }
                id.identStart--;
            }
            id.identStart++;
            while (id.identEnd < docLength) {
                char ch = document.getChar(id.identEnd);
                if (!isWordPart(ch)) {
                    break;
                }
                if (!isPlainWordPart(ch)) {
                    id.wordEnd = id.identEnd;
                }
                id.identEnd++;
            }
            id.extract(document);
        } catch (BadLocationException e) {
            // ignore
        }

        return id;
    }

    public static class WordRegion {
        public int identStart;
        public int identEnd;
        public int wordStart = -1, wordEnd = -1;
        public String identifier = "";
        public String word = "";

        WordRegion(int offset) {
            identStart = offset;
            identEnd = offset;
        }

        void extract(IDocument document) throws BadLocationException {
            if (wordStart < 0) wordStart = identStart;
            if (wordEnd < 0) wordEnd = identEnd;
            identifier = document.get(identStart, identEnd - identStart);
            word = document.get(wordStart, wordEnd - wordStart);
        }

        public boolean isEmpty() {
            return word.isEmpty();
        }
    }

    private static long packSpan(int offset, int length, boolean namePart) {
        return ((long) (offset | (namePart ? 0x80000000 : 0)) << 32) | (length & 0xffffffffL);
    }

    private static int spanOffset(long packed) {
        return ((int) (packed >>> 32)) & 0x7fffffff;
    }

    private static int spanLength(long packed) {
        return (int) packed;
    }

    private static boolean spanIsNamePart(long packed) {
        return ((int) (packed >>> 32)) < 0;
    }

    private boolean containsSeparator(@NotNull IDocument document, int offset, int length) throws BadLocationException {
        for (int i = 0; i < length; i++) {
            if (document.getChar(offset + i) == structSeparator) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns identifier under cursor position or empty word region
     */
    @NotNull
    public WordRegion extractIdentifier(@NotNull IDocument document, @NotNull IRegion region, @Nullable SQLRuleManager ruleManager) {
        if (ruleManager == null) {
            return detectIdentifier(document, region);
        }

        final WordRegion id = new WordRegion(region.getOffset());
        try {
            IRegion line = document.getLineInformationOfOffset(region.getOffset());

            final TPRuleBasedScanner scanner = new TPRuleBasedScanner();
            scanner.setRules(ruleManager.getAllRules());
            scanner.setRange(document, line.getOffset(), line.getLength());

            final int cursor = region.getOffset();
            long[] prevTokens = null;
            int prevCount = 0;
            int wordStart = -1, wordEnd = -1;

            TPToken token = scanner.nextToken();
            while (!token.isEOF()) {
                if (token instanceof TPTokenAbstract && !token.isWhitespace()) {
                    int tokStart = scanner.getTokenOffset();
                    int tokEnd = scanner.getTokenEndOffset();
                    if (tokStart > cursor) {
                        return id; // cursor is before this token and no token covered it
                    }
                    if (tokStart <= cursor && tokEnd > cursor) {
                        if (!TableReferencesAnalyzer.isNamePartToken(token)) {
                            return id; // there is no identifier at the given position
                        }
                        wordStart = tokStart;
                        wordEnd = tokEnd;
                        break;
                    }
                    if (prevTokens == null) {
                        prevTokens = new long[8];
                    } else if (prevCount == prevTokens.length) {
                        prevTokens = Arrays.copyOf(prevTokens, prevCount * 2);
                    }
                    prevTokens[prevCount++] = packSpan(tokStart, tokEnd - tokStart,
                        TableReferencesAnalyzer.isNamePartToken(token));
                }
                token = scanner.nextToken();
            }
            if (wordStart < 0) {
                return id;
            }

            String word = document.get(wordStart, wordEnd - wordStart);
            id.word = word;
            id.wordStart = wordStart;
            id.wordEnd = wordEnd;
            id.identStart = wordStart;
            id.identEnd = wordEnd;

            // Explore identifier to the left
            int leftStart = -1;
            int leftLength = 0;
            for (int i = prevCount; i - 2 >= 0;) {
                long sepSpan = prevTokens[--i];
                int sepOffset = spanOffset(sepSpan);
                int sepLength = spanLength(sepSpan);
                if (!containsSeparator(document, sepOffset, sepLength)) {
                    break;
                }
                long nameSpan = prevTokens[--i];
                if (!spanIsNamePart(nameSpan)) {
                    break;
                }
                leftStart = i;
                leftLength += sepLength + spanLength(nameSpan);
                id.identStart = spanOffset(nameSpan);
            }
            StringBuilder sb = null;
            if (leftStart >= 0) {
                // Assemble the identifier once from left to right to avoid quadratic insert(0) on long chains
                sb = new StringBuilder(leftLength + word.length());
                for (int i = leftStart; i < prevCount; i += 2) {
                    long nameSpan = prevTokens[i];
                    long sepSpan = prevTokens[i + 1];
                    sb.append(document.get(spanOffset(nameSpan), spanLength(nameSpan)));
                    sb.append(document.get(spanOffset(sepSpan), spanLength(sepSpan)));
                }
                sb.append(word);
            }
            // Explore identifier to the right
            while (true) {
                TPToken sepToken = nextFilteredToken(scanner);
                if (sepToken == null) {
                    break;
                }
                int sepOffset = scanner.getTokenOffset();
                int sepLength = scanner.getTokenLength();
                if (!containsSeparator(document, sepOffset, sepLength)) {
                    break;
                }
                TPToken nameToken = nextFilteredToken(scanner);
                if (nameToken == null) {
                    break;
                }
                if (!TableReferencesAnalyzer.isNamePartToken(nameToken)) {
                    break;
                }
                int nameOffset = scanner.getTokenOffset();
                int nameLength = scanner.getTokenLength();
                String sepText = document.get(sepOffset, sepLength);
                String suffixWord = document.get(nameOffset, nameLength);
                if (sb == null) {
                    sb = new StringBuilder(word);
                }
                sb.append(sepText).append(suffixWord);
                id.identEnd = nameOffset + nameLength;
            }

            id.identifier = sb != null ? sb.toString() : word;
            return id;
        } catch (BadLocationException e) {
            return id;
        }
    }

    @Nullable
    private static TPToken nextFilteredToken(TPRuleBasedScanner scanner) {
        TPToken token = scanner.nextToken();
        while (!token.isEOF()) {
            if (token instanceof TPTokenAbstract && !token.isWhitespace()) {
                return token;
            }
            token = scanner.nextToken();
        }
        return null;
    }
}
