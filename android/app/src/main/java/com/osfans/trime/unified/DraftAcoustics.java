// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Decides how to decode a finished take. No words, speaker data or endpoint actions. */
final class DraftAcoustics {
    private DraftAcoustics() {}

    static double[] features(float[] pcm, int rate, BooleanSupplier cancelled) {
        if (rate != 16_000 || pcm == null || pcm.length <= 40 * rate || pcm.length > 60 * rate) return null;
        int step = rate / 50, count = pcm.length / step;
        double[] levels = new double[count];
        for (int i = 0; i < count; i++) {
            if (i % 50 == 0 && cancelled.getAsBoolean()) return null;
            double energy = 0;
            for (int j = step * i; j < step * (i + 1); j++) {
                double x = pcm[j];
                if (!Double.isFinite(x)) return null;
                energy += x * x;
            }
            levels[i] = Math.sqrt(energy / step);
        }
        double[] sorted = levels.clone();
        Arrays.sort(sorted);
        double peak = Math.max(.0001, sorted[count * 9 / 10]);
        double floor = sorted[count / 10];
        double active = Math.max(.0003, Math.max(peak * .14, floor * 2.4));
        int voiced = 0, transitions = 0, occupied = 0, perSecond = 0;
        int quiet = 0, longest = 0, longPause = 0, beats = 0, last = -12;
        double variation = 0;
        for (int i = 0; i < count; i++) {
            if (levels[i] >= active) {
                voiced++;
                perSecond++;
                if (quiet >= 3) transitions++;
                if (quiet >= 25) longPause += quiet;
                quiet = 0;
            } else {
                longest = Math.max(longest, ++quiet);
            }
            if (i % 50 == 49) {
                if (perSecond >= 10) occupied++;
                perSecond = 0;
            }
            if (i > 0) variation += Math.min(1, Math.abs(levels[i] - levels[i-1]) / peak);
            if (i >= 4 && i > last + 5 && levels[i] >= Math.max(active, .4 * peak)
                    && levels[i] > 2 * levels[i-4]) {
                beats++;
                last = i;
            }
        }
        if (quiet >= 25) longPause += quiet;
        double seconds = count / 50.0;
        return new double[]{seconds, voiced / (double) count, occupied / seconds,
            transitions / seconds, longPause / (double) count, longest / 50.0, beats / seconds,
            variation / count, Math.min(1, floor / peak), Math.min(1, sorted[count / 2] / peak)};
    }
}
