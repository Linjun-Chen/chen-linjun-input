// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.Arrays;

/** Tracks speech and stores the PCM received during a take. */
final class SpeechCaptureBuffer implements VoiceCapture.PcmSink {
    private final float[] audio;
    private final Signal signal;
    private final int automaticPadding;
    private final int levelWindow;

    @FunctionalInterface
    interface SpeechCheck {
        boolean containsSpeech(float[] pcm, int length, double peakRms);
    }

    SpeechCaptureBuffer(int rate, int maxSeconds, int pauseMillis) {
        audio = new float[rate * maxSeconds];
        signal = new Signal(rate, pauseMillis);
        automaticPadding = rate / 3;
        levelWindow = Math.max(1, rate / 50);
    }

    boolean isEmpty() {
        return signal.frames == 0;
    }

    int recordedFrames() {
        return (int) signal.frames;
    }

    @Override public long frameCount() {
        return signal.frames;
    }

    @Override public int remaining() {
        return audio.length - recordedFrames();
    }

    @Override public double append(short[] frame, int length) {
        int offset = recordedFrames();
        for (int i = 0; i < length; i++) audio[offset + i] = frame[i] / 32768.0f;
        return signal.observe(frame, length);
    }

    @Override public boolean reachedPause() {
        return signal.reachedPause();
    }

    float[] finish(boolean cancelled, boolean userStopped) {
        return finish(cancelled, userStopped, null);
    }

    float[] finish(boolean cancelled, boolean userStopped, SpeechCheck quietSpeech) {
        int size = recordedFrames();
        if (cancelled || size == 0 || !hasChangingSamples()) return new float[0];
        if (signal.speechFrames < signal.minimumSpeech) {
            if (quietSpeech == null || !quietSpeech.containsSpeech(audio, size, signal.peakRms)) {
                return new float[0];
            }
            return Arrays.copyOf(audio, size);
        }
        if (userStopped || signal.endPause == 0) return Arrays.copyOf(audio, size);
        int end = Math.min(size, (int) signal.lastLoud + automaticPadding);
        if (quietSpeech != null && end < size) {
            // The pause threshold can miss a soft ending that was already recorded.
            double endingPeak = trailingPeakRms(end);
            if (endingPeak > 0 && quietSpeech.containsSpeech(Arrays.copyOfRange(audio, end, size),
                    size - end, endingPeak)) {
                end = size;
            }
        }
        return Arrays.copyOf(audio, end);
    }

    private double trailingPeakRms(int from) {
        int size = recordedFrames();
        double peakPower = 0;
        for (int offset = from; offset < size; offset += levelWindow) {
            double power = 0;
            int limit = Math.min(size, offset + levelWindow);
            for (int i = offset; i < limit; i++) {
                power += audio[i] * audio[i];
            }
            peakPower = Math.max(peakPower, power);
        }
        return Math.sqrt(peakPower / levelWindow);
    }

    boolean hasChangingSamples() {
        return signal.hasChangingSamples();
    }

    static final class Signal {
        private final int endPause;
        private final int waitForSpeech;
        private final int minimumSpeech;
        private int minimumSample = Short.MAX_VALUE;
        private int maximumSample = Short.MIN_VALUE;
        private long frames;
        private long speechFrames;
        private long lastLoud;
        private double peakRms;
        private double quiet = 0.002;

        Signal(int rate, int pauseMillis) {
            endPause = rate * pauseMillis / 1000;
            waitForSpeech = 8 * rate;
            minimumSpeech = rate / 6;
        }

        double observe(short[] buffer, int count) {
            double squares = 0;
            for (int i = 0; i < count; i++) {
                int value = buffer[i];
                minimumSample = Math.min(minimumSample, value);
                maximumSample = Math.max(maximumSample, value);
                float sample = value / 32768.0f;
                squares += sample * sample;
            }
            frames += count;
            double rms = Math.sqrt(squares / count);
            peakRms = Math.max(peakRms, rms);
            if (rms > Math.max(0.007, quiet * 2.7)) {
                speechFrames += count;
                lastLoud = frames;
            } else {
                quiet = 0.98 * quiet + 0.02 * rms;
            }
            return rms;
        }

        boolean reachedPause() {
            return endPause > 0 && (speechFrames >= minimumSpeech && hasChangingSamples()
                ? frames - lastLoud >= endPause : frames >= waitForSpeech);
        }

        boolean hasChangingSamples() {
            // A stuck input may have a large DC offset and a little quantization jitter.
            return maximumSample - minimumSample > 2;
        }
    }

    /** Shortens a long quiet tail for a second reading without changing the original audio. */
    static float[] shortenQuietTail(float[] samples, int rate) {
        int window = rate / 100;
        int padding = rate * 320 / 1000;
        int minimumTrim = rate / 5;
        double activity = window * 0.0025 * 0.0025;
        for (int end = samples.length; end >= window; end -= window) {
            double squares = 0;
            for (int index = end - window; index < end; index++) {
                squares += samples[index] * samples[index];
            }
            if (squares > activity) {
                return samples.length - end >= padding + minimumTrim
                    ? Arrays.copyOf(samples, end + padding) : samples;
            }
        }
        return samples;
    }
}
