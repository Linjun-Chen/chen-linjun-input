// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.Arrays;

/** Finds a sustained pause near the middle of a long recognition window. */
final class SpeechSegments {
    // The packaged X-ASR encoder has a finite positional context.
    private static final int TRANSDUCER_DIRECT_SECONDS = 40;
    // Read through the 24-second cut search plus the 5-second minimum remainder.
    static final int MAX_LOOKAHEAD_SECONDS = 29;

    private SpeechSegments() {}

    static boolean needsSegmentation(int frameCount, int rate, boolean continuous, boolean transducer) {
        return continuous || (transducer && frameCount > TRANSDUCER_DIRECT_SECONDS * rate);
    }

    static void appendPart(StringBuilder transcript, String part) {
        if (transcript.length() != 0 && !part.isEmpty()) {
            int previous = transcript.codePointBefore(transcript.length());
            int next = part.codePointAt(0);
            // A decoding boundary may be in the middle of a phrase or formula.
            if (latinOrDigit(next) && (latinOrDigit(previous) || ".!,?:".indexOf(previous) >= 0)) {
                transcript.append(' ');
            }
        }
        transcript.append(part);
    }

    private static boolean latinOrDigit(int character) {
        return Character.isDigit(character) || Character.UnicodeScript.of(character) == Character.UnicodeScript.LATIN;
    }

    static int firstSignal(float[] samples, int end) {
        int start = 0;
        while (start < end && Math.abs(samples[start]) <= VoiceEngine.PCM_SILENCE) start++;
        return start;
    }

    static int lastSignalEnd(float[] samples, int start, int end) {
        while (end > start && Math.abs(samples[end - 1]) <= VoiceEngine.PCM_SILENCE) end--;
        return end;
    }

    static int end(float[] samples, int from, int rate) {
        int remaining = samples.length - from;
        if (remaining <= 18 * rate) return samples.length;

        int start = from + 9 * rate;
        int target = from + 15 * rate;
        int limit = Math.min(from + 24 * rate, samples.length - 5 * rate);
        int step = rate / 50;
        int frames = (limit - start) / step;
        double[] levels = new double[frames];
        for (int frame = 0; frame < frames; frame++) {
            int offset = start + frame * step;
            double energy = 0;
            for (int index = offset; index < offset + step; index++) {
                energy += samples[index] * samples[index];
            }
            levels[frame] = Math.sqrt(energy / step);
        }
        double[] ordered = levels.clone();
        Arrays.sort(ordered);
        double quiet = Math.max(.004, Math.min(.018, ordered[frames / 5] * 1.8));
        int nearest = -1;
        int pauseStart = 0;
        int quietest = limit;
        double quietestLevel = Double.POSITIVE_INFINITY;
        for (int frame = 0; frame <= frames; frame++) {
            int at = start + frame * step;
            if (frame < frames && at >= limit - 3 * rate && levels[frame] <= quietestLevel) {
                quietest = at + step / 2;
                quietestLevel = levels[frame];
            }
            if (frame < frames && levels[frame] <= quiet) continue;
            if (frame - pauseStart >= 16) {
                int middle = start + (pauseStart + frame) * step / 2;
                if (nearest < 0 || Math.abs(middle - target) < Math.abs(nearest - target)) nearest = middle;
            }
            pauseStart = frame + 1;
        }
        if (nearest >= 0) return nearest;
        return remaining <= 24 * rate ? samples.length : quietest;
    }
}
