// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.os.Build;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;

final class DictationConnection {
    private DictationConnection() {}

    static DictationRange read(InputConnection connection, int before) {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                SurroundingText text = connection.getSurroundingText(before, DictationRange.CONTEXT, 0);
                if (text != null && text.getOffset() >= 0) {
                    return DictationRange.read(text.getText(), text.getOffset(), text.getSelectionStart(),
                        text.getSelectionEnd(), before);
                }
            }
            ExtractedTextRequest request = new ExtractedTextRequest();
            request.hintMaxChars = before + DictationRange.CONTEXT;
            ExtractedText text = connection.getExtractedText(request, 0);
            if (text == null || text.partialStartOffset != -1) return null;
            return DictationRange.read(text.text, text.startOffset, text.selectionStart, text.selectionEnd, before);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    static boolean matches(InputConnection connection, DictationRange expected) {
        // Request the full anchor plus the utterance so the entire replacement can be compared.
        int before = expected.before().length();
        return expected.equals(read(connection, before));
    }

    static boolean replace(InputConnection connection, int start, int end, String result) {
        try {
            return Build.VERSION.SDK_INT >= 34 && connection.replaceText(start, end, result, 1, null);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
