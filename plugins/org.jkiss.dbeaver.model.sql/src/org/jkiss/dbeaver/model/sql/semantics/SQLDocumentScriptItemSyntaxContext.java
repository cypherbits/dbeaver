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
package org.jkiss.dbeaver.model.sql.semantics;

import org.jkiss.code.NotNull;
import org.jkiss.code.Nullable;
import org.jkiss.dbeaver.Log;
import org.jkiss.dbeaver.model.sql.semantics.model.SQLQueryModel;

import java.util.Arrays;
import java.util.List;

public class SQLDocumentScriptItemSyntaxContext {
    private static final Log log = Log.getLog(SQLDocumentScriptItemSyntaxContext.class);
    private static final int[] EMPTY_OFFSETS = new int[0];
    private static final SQLQuerySymbolEntry[] EMPTY_TOKENS = new SQLQuerySymbolEntry[0];
    private static final int INITIAL_CAPACITY = 16;
    @NotNull
    private final Object lock = new Object();
    @NotNull
    private int[] offsets = EMPTY_OFFSETS;
    @NotNull
    private SQLQuerySymbolEntry[] tokens = EMPTY_TOKENS;
    private int size = 0;
    private boolean sorted = true;
    @NotNull
    private final String originalText;
    @NotNull
    private final SQLQueryModel queryModel;
    private final int initialPosition;
    private int length;
    private boolean hasContextBoundaryAtLength = true;
    private boolean isDirty = false;
    @Nullable
    private List<SQLQueryRecognitionProblemInfo> problems = null;

    public SQLDocumentScriptItemSyntaxContext(
        int initialPosition,
        @NotNull String originalText,
        @NotNull SQLQueryModel queryModel,
        int length
    ) {
        this.initialPosition = initialPosition;
        this.originalText = originalText;
        this.queryModel = queryModel;
        this.length = length;
    }

    public int getInitialPosition() {
        return this.initialPosition;
    }

    @NotNull
    public String getOriginalText() {
        return this.originalText;
    }

    @NotNull
    public SQLQueryModel getQueryModel() {
        return this.queryModel;
    }

    public int length() {
        return this.length;
    }

    public boolean hasContextBoundaryAtLength() {
        return this.hasContextBoundaryAtLength;
    }

    public void setHasContextBoundaryAtLength(boolean hasContextBoundaryAtLength) {
        this.hasContextBoundaryAtLength = hasContextBoundaryAtLength;
    }

    public boolean isDirty() {
        synchronized (this.lock) {
            return this.isDirty;
        }
    }

    public void setProblems(@Nullable List<SQLQueryRecognitionProblemInfo> problems) {
        this.problems = problems;
    }

    @Nullable
    public List<SQLQueryRecognitionProblemInfo> getProblems() {
        return problems;
    }

    private void ensureSorted() {
        if (this.sorted) {
            return;
        }
        // Pack offset in the high 32 bits and insertion index in the low 32 bits so that
        // equal offsets keep the last registered token (matching map put/overwrite order).
        long[] keys = new long[this.size];
        for (int i = 0; i < this.size; i++) {
            keys[i] = (((long) this.offsets[i]) << 32) | (i & 0xffffffffL);
        }
        Arrays.sort(keys);
        int[] newOffsets = new int[this.size];
        SQLQuerySymbolEntry[] newTokens = new SQLQuerySymbolEntry[this.size];
        int w = 0;
        for (int i = 0; i < this.size; ) {
            long offset = keys[i] >>> 32;
            int j = i;
            while (j + 1 < this.size && (keys[j + 1] >>> 32) == offset) {
                j++;
            }
            int src = (int) keys[j];
            newOffsets[w] = this.offsets[src];
            newTokens[w] = this.tokens[src];
            w++;
            i = j + 1;
        }
        this.offsets = newOffsets;
        this.tokens = newTokens;
        this.size = w;
        this.sorted = true;
    }

    private int lowerBound(int offset) {
        int lo = 0, hi = this.size;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (this.offsets[mid] < offset) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    @Nullable
    public SQLTokenEntryAtOffset findToken(int offset) {
        synchronized (this.lock) {
            this.ensureSorted();
            int lo = 0, hi = this.size - 1, idx = -1;
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1;
                if (this.offsets[mid] <= offset) {
                    idx = mid;
                    lo = mid + 1;
                } else {
                    hi = mid - 1;
                }
            }
            if (idx >= 0) {
                SQLQuerySymbolEntry entry = this.tokens[idx];
                int entryOffset = this.offsets[idx];
                if (entry != null && entryOffset <= offset && entryOffset + entry.getInterval().length() > offset) {
                    return new SQLTokenEntryAtOffset(entryOffset, entry);
                }
            }
            return null;
        }
    }

    public void registerToken(int offset, @NotNull SQLQuerySymbolEntry token) {
        synchronized (this.lock) {
            if (this.size == this.offsets.length) {
                int newCapacity = this.offsets.length == 0 ? INITIAL_CAPACITY : this.offsets.length * 2;
                this.offsets = Arrays.copyOf(this.offsets, newCapacity);
                this.tokens = Arrays.copyOf(this.tokens, newCapacity);
            }
            if (this.sorted && this.size > 0 && offset < this.offsets[this.size - 1]) {
                this.sorted = false;
            }
            this.offsets[this.size] = offset;
            this.tokens[this.size] = token;
            this.size++;
            this.isDirty = true;
        }
    }

    public void applyDelta(int offset, int oldLength, int newLength) {
        synchronized (this.lock) {
            if (oldLength > 0) {
                // TODO remove the affected fragment and apply offset for the rest
                throw new UnsupportedOperationException();
            }
            if (oldLength < 0) {
                throw new UnsupportedOperationException("Negative old length not supported at the moment");
            }
            if (newLength < 0) {
                throw new UnsupportedOperationException("Negative delta not supported at the moment");
            }
            this.ensureSorted();
            int idx = this.lowerBound(offset);
            for (int i = idx; i < this.size; i++) {
                this.offsets[i] += newLength;
            }
            this.length += newLength;
            this.isDirty = true;
        }
    }

    public void clear() {
        synchronized (this.lock) {
            this.offsets = EMPTY_OFFSETS;
            this.tokens = EMPTY_TOKENS;
            this.size = 0;
            this.sorted = true;
        }
    }

    public void refreshCompleted() {
        synchronized (this.lock) {
            this.isDirty = false;
        }
    }
}
