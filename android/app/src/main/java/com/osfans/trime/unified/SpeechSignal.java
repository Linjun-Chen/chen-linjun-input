// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.Arrays;

/** 16 kHz mono PCM. Never change a saved take, a review clip, or the microphone gain. */
final class SpeechSignal {
    private static final int BLOCK = 320;
    private static final int LONG_TAKE = 16000;
    private static final float UNIT = 1f / 32768f;

    private SpeechSignal() {}

    /**
     * Reject flat input, isolated clicks and stationary backgrounds. Only consider
     * gain when the envelope has both a quiet floor and sustained active frames.
     * The existing VAD must still accept a quiet take before it can be decoded.
     */
    static float[] prepare(float[] pcm, int length, boolean boost) {
        if (length < BLOCK * 2 || length > pcm.length) return null;
        int n = length / BLOCK;
        double[] power = new double[n];
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        double total = 0;
        for (int j = 0, i = 0; i < length; ++j) {
            double sum = 0, squares = 0;
            int end = Math.min(length, i + BLOCK);
            for (; i < end; i++) {
                float s = pcm[i];
                if (!Float.isFinite(s)) return null;
                min = Math.min(min, s);
                max = Math.max(max, s);
                sum += s;
                squares += s * s;
            }
            total += sum;
            // Remove DC for level decisions. Skip a trailing, partial block.
            if (j < n) power[j] = Math.max(0, squares - sum * sum / BLOCK);
        }
        if (max - min <= 2 * UNIT) return null;
        if (length < 16000 / 2) return pcm;
        // Retain time order for burst and tonal checks. Even a 60 second take
        // needs only 3,000 values per array, with no PCM copy for normal speech.
        double[] ordered = power.clone();
        Arrays.sort(power);
        double high = power[n - 1];
        double low = power[n / 4];
        if (high <= 0 || power[n - 3] <= 0) return null;
        if (power[n * 9 / 10] < low * 2 && high < low * 4) return null;
        // Below this level the quantization floor can resemble a pure tone.
        if (high >= 0.006 && backgroundOnly(pcm, ordered, high,
                n > 65 && power[n * 9 / 10] < low * 3 && high < low * 10)) return null;
        if (!boost || length < LONG_TAKE || power[n * 9 / 10] < low * 4
                || power[n - 8] < high * 0.0025) return pcm;
        float mean = (float) (total / length);
        float peak = Math.max(max - mean, mean - min);
        if (peak > 0.025f || peak < 8 * UNIT) return pcm;
        // Avoid needless subtraction, especially on quantized microphone samples.
        float bias = Math.abs(mean) > peak * 0.25f ? mean : 0;
        float gain = Math.min(256f, 0.15f / peak);
        float[] normalized = new float[length];
        for (int i = 0; i < length; ++i) normalized[i] = (pcm[i] - bias) * gain;
        return normalized;
    }

    /**
     * Loud beeps, low rumble and separated taps can all pass an RMS threshold.
     * Compare first and second differences over 20 ms, with an allowance for
     * the PCM step. A single tone concentrates power at one frequency, so the
     * product of the zeroth and second moments approaches the first squared.
     * Require evidence over the whole take. A chime before speech is fine.
     */
    private static boolean backgroundOnly(float[] pcm, double[] power, double high, boolean steady) {
        double floor = BLOCK * UNIT * UNIT;
        double tonal = 0, total = 0;
        boolean rumble = true;
        int other = 0, quiet = 0, longest = 0, run = 0;
        for (int k = 0; k < power.length; ++k) {
            double e = power[k];
            if (e < floor) ++quiet;
            run = e > floor * 8 ? run + 1 : 0;
            longest = Math.max(longest, run);
            // A broad spectrum and sustained input rule out all three cases.
            if (!rumble && !steady && other > power.length / 10 && longest > 5) return false;
            if (e == 0) continue;
            int offset = k * BLOCK;
            double previous = pcm[offset + 1] - pcm[offset];
            double first = previous * previous, second = 0;
            for (int i = offset + 2; i < offset + BLOCK; ++i) {
                double d = pcm[i] - pcm[i - 1];
                double delta = d - previous;
                first += d * d;
                second += delta * delta;
                previous = d;
            }
            total += e;
            double residual = second - 2 * floor;
            if (residual >= 0.001 * e) rumble = false;
            if (residual >= 0.008 * e) steady = false;
            if (residual * e - first * first < 0.003 * first * e) tonal += e;
            else if (e > floor * 10 && e > high * 0.0001) ++other;
        }
        return rumble || steady || (tonal > total * 0.94 && other <= power.length / 10)
                || (quiet > power.length / 2 && longest <= 5);
    }

    static double peakRms(float[] pcm) {
        double high = 0;
        for (int i = 0; i < pcm.length;) {
            int end = Math.min(i + BLOCK, pcm.length);
            int count = end - i;
            double power = 0;
            while (i < end) {
                float s = pcm[i++];
                power += s * s;
            }
            high = Math.max(high, power / count);
        }
        return Math.sqrt(high);
    }
}
