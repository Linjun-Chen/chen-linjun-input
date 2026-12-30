// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Objects;

/** Evidence for an absolute editor selection and the text directly around it. */
final class DictationRange {
    static final int CONTEXT = 96;
    static final int MAX_TEXT = 32_768;

    private final int start;
    private final int end;
    private final String before;
    private final String selected;
    private final String after;

    private DictationRange(int start, int end, String before, String selected, String after) {
        this.start = start;
        this.end = end;
        this.before = before;
        this.selected = selected;
        this.after = after;
    }

    int start() { return start; }
    int end() { return end; }
    String before() { return before; }
    boolean emptyField() {
        return start == 0 && end == 0 && before.isEmpty() && selected.isEmpty() && after.isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof DictationRange)) return false;
        DictationRange range = (DictationRange) other;
        return start == range.start && end == range.end && before.equals(range.before)
            && selected.equals(range.selected) && after.equals(range.after);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, end, before, selected, after);
    }

    static DictationRange read(CharSequence text, int offset, int selectionStart, int selectionEnd, int beforeLimit) {
        if (text == null || offset < 0 || selectionStart < 0 || selectionStart > selectionEnd
                || selectionEnd > text.length() || (long) offset + selectionEnd > Integer.MAX_VALUE
                || selectionEnd - selectionStart > MAX_TEXT
                || splitsCharacter(text, selectionStart) || splitsCharacter(text, selectionEnd)) return null;
        int from = Math.max(0, selectionStart - beforeLimit);
        int to = selectionEnd + Math.min(CONTEXT, text.length() - selectionEnd);
        return new DictationRange(offset + selectionStart, offset + selectionEnd,
            text.subSequence(from, selectionStart).toString(), text.subSequence(selectionStart, selectionEnd).toString(),
            text.subSequence(selectionEnd, to).toString());
    }

    DictationRange afterReplacement(String text) {
        if (text.length() > MAX_TEXT || (long) start + text.length() > Integer.MAX_VALUE) return null;
        int cursor = start + text.length();
        return new DictationRange(cursor, cursor, before + text, "", after);
    }

    private static boolean splitsCharacter(CharSequence text, int position) {
        return position > 0 && position < text.length()
            && Character.isHighSurrogate(text.charAt(position - 1)) && Character.isLowSurrogate(text.charAt(position));
    }
}
