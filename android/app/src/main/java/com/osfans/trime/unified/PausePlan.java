// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Partition a completed recording, keeping every sample. Does not stop or pause capture. */
final class PausePlan {
    private PausePlan() {}

    static int[] ends(float[] samples, int rate, int targetSeconds, BooleanSupplier stopped) {
        if (samples == null || rate != 16000 || targetSeconds < 6 || targetSeconds > 15
                || samples.length <= rate * 40 || samples.length > rate * 60 || stopped.getAsBoolean()) return null;
        final int step = rate / 50;
        final int frames = (samples.length + step - 1) / step;
        final int segments = Math.round(samples.length / (float)(rate * targetSeconds));
        final double average = (double)samples.length / step / segments;
        double[] rms = new double[frames];
        for (int i = 0; i < frames; i++) {
            if ((i & 63) == 0 && stopped.getAsBoolean()) return null;
            int start = i * step, limit = Math.min(start + step, samples.length);
            double sum = 0;
            for (int j = start; j < limit; ++j) {
                double v = samples[j];
                if (!Double.isFinite(v)) return null;
                sum += v * v;
            }
            rms[i] = Math.sqrt(sum / (limit - start));
        }
        double[] order = rms.clone();
        Arrays.sort(order);
        double peak = order[frames * 9 / 10];
        if (peak < 1.0 / 32768) return null;
        double floor = Math.max(1.0 / 32768, Math.max(order[frames / 10] * 1.8, peak * .065));
        double[] pause = new double[frames + 1];
        // The narrow window deters mid-word cuts. The wider one favors genuine pauses.
        for (int i = 10; i <= frames - 10; i += 2) {
            double near = 0, wide = 0;
            for (int j = i - 10; j < i + 10; ++j) {
                double level = Math.min(6.0, rms[j] / floor);
                wide += Math.min(1, level);
                if (j >= i-3 && j < i+3) near += level;
            }
            pause[i] = near / 6.0 + wide / 20.0;
        }
        int lo = (int)Math.ceil(.53 * average);
        int hi = (int)Math.floor(1.48 * average);
        int[][] back = new int[segments+1][frames+1];
        double[] last = new double[frames+1], next = new double[frames+1];
        Arrays.fill(last, Double.POSITIVE_INFINITY);
        last[0] = 0;
        for (int k = 1; k <= segments; k++) {
            Arrays.fill(next, Double.POSITIVE_INFINITY);
            int left = Math.max(k*lo, frames-(segments-k)*hi);
            int right = Math.min(k*hi, frames-(segments-k)*lo);
            if (k != segments && (left & 1) != 0) left++;
            for (int end = left; end <= right; end += 2) {
                if (stopped.getAsBoolean()) return null;
                int first = Math.max(0,end-hi);
                first += first & 1;
                for (int from = first; from <= end-lo; from += 2) {
                    if (!Double.isFinite(last[from])) continue;
                    double delta = (end-from-average) / average;
                    double cost = last[from] + 4.0 * delta * delta + pause[end];
                    if (cost < next[end]) {
                        next[end] = cost;
                        back[k][end] = from;
                    }
                }
            }
            double[] temp = last; last = next; next = temp;
        }
        if (!Double.isFinite(last[frames]) || stopped.getAsBoolean()) return null;
        int[] ends = new int[segments];
        int edge = frames;
        for (int k = segments; k >= 1; --k) {
            ends[k-1] = k == segments ? samples.length : step * edge;
            int begin = back[k][edge];
            if (begin >= edge || edge - begin < lo || edge - begin > hi) return null;
            edge = begin;
        }
        return edge == 0 ? ends : null;
    }
}
