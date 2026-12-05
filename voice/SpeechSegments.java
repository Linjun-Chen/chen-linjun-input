// SPDX-License-Identifier: MIT
package local.rime.voice;

import java.util.Arrays;

/** Finds a sustained pause near the middle of a long recognition window. */
final class SpeechSegments {
    // The packaged X-ASR encoder has a finite positional context.
    private static final int X_ASR_DIRECT_SECONDS = 40;

    private SpeechSegments() {}

    static boolean needsSegmentation(int frameCount, int rate, boolean continuous, boolean xAsr) {
        if (xAsr) return frameCount > X_ASR_DIRECT_SECONDS * rate;
        return continuous;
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
