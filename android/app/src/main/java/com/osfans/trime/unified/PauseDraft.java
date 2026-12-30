// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/** QA practice only. Never deliver partial transcripts on an interrupted or empty part. */
final class PauseDraft {
    private PauseDraft() {}

    static String read(float[] pcm, int rate, Function<float[], String> decode, BooleanSupplier blocked) {
        try {
            int[] ends = PausePlan.ends(pcm, rate, 12, blocked);
            if (ends == null) return null;
            int start = 0;
            StringBuilder text = new StringBuilder();
            for (int end : ends) {
                if (blocked.getAsBoolean() || end <= start || end > pcm.length) return null;
                String part = decode.apply(Arrays.copyOfRange(pcm, start, end));
                if (blocked.getAsBoolean() || part == null || part.trim().isEmpty()) return null;
                SpeechSegments.appendPart(text, part);
                if (text.length() > 4096) return null;
                start = end;
            }
            if (start != pcm.length || blocked.getAsBoolean()) return null;
            String draft = text.toString();
            return BilingualCheck.mixed(draft) ? draft : null;
        } catch (RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
