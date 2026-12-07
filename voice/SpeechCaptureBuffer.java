// SPDX-License-Identifier: MIT
package local.rime.voice;

import java.util.Arrays;

/** Tracks speech and stores the PCM received during a take. */
final class SpeechCaptureBuffer {
    private final float[] audio;
    private final int endPause;
    private final int waitForSpeech;
    private final int minimumSpeech;
    private final int automaticPadding;
    private int size;
    private int minimumSample = Short.MAX_VALUE;
    private int maximumSample = Short.MIN_VALUE;
    private int speechSamples;
    private int lastLoud;
    private double peakRms;
    private double quiet = 0.002;

    @FunctionalInterface
    interface SpeechCheck {
        boolean containsSpeech(float[] pcm, int length, double peakRms);
    }

    SpeechCaptureBuffer(int rate, int maxSeconds, int pauseMillis) {
        audio = new float[rate * maxSeconds];
        endPause = rate * pauseMillis / 1000;
        waitForSpeech = 8 * rate;
        minimumSpeech = rate / 6;
        automaticPadding = rate / 3;
    }

    boolean isEmpty() {
        return size == 0;
    }

    int remaining() {
        return audio.length - size;
    }

    double append(short[] frame, int length) {
        double square = 0;
        for (int index = 0; index < length; index++) {
            int value = frame[index];
            minimumSample = Math.min(minimumSample, value);
            maximumSample = Math.max(maximumSample, value);
            float sample = value / 32768.0f;
            audio[size + index] = sample;
            square += sample * sample;
        }
        size += length;
        double rms = Math.sqrt(square / length);
        peakRms = Math.max(peakRms, rms);
        if (rms > Math.max(0.007, quiet * 2.7)) {
            speechSamples += length;
            lastLoud = size;
        } else {
            quiet = 0.98 * quiet + 0.02 * rms;
        }
        return rms;
    }

    boolean reachedPause() {
        return endPause > 0 && (speechSamples >= minimumSpeech && hasChangingSamples()
            ? size - lastLoud >= endPause : size >= waitForSpeech);
    }

    float[] finish(boolean cancelled, boolean userStopped) {
        return finish(cancelled, userStopped, null);
    }

    float[] finish(boolean cancelled, boolean userStopped, SpeechCheck quietSpeech) {
        if (cancelled || size == 0 || !hasChangingSamples()) return new float[0];
        if (speechSamples < minimumSpeech) {
            if (quietSpeech == null || !quietSpeech.containsSpeech(audio, size, peakRms)) {
                return new float[0];
            }
            return Arrays.copyOf(audio, size);
        }
        // In manual mode the end of the recording also sets the end of the utterance.
        int end = userStopped || endPause == 0 ? size : Math.min(size, lastLoud + automaticPadding);
        return Arrays.copyOf(audio, end);
    }

    private boolean hasChangingSamples() {
        // A stuck input can have a strong DC offset and two quantization steps of jitter.
        return maximumSample - minimumSample > 2;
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
