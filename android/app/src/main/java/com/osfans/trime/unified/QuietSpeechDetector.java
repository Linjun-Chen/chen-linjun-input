// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import android.content.res.AssetManager;
import android.util.Log;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Checks low-level PCM before passing a finished take to the recognizer. */
final class QuietSpeechDetector {
    private static final String MODEL = "speech/silero_vad.onnx";
    private static final int WINDOW = 512;
    private static final double MIN_RMS = 0.00018;
    private static final int SUPPORT_WINDOWS = 10;
    private static final int REQUIRED_WINDOWS = 6;
    private static final int WINDOW_MASK = (1 << SUPPORT_WINDOWS) - 1;

    static boolean hasSpeech(AssetManager assets, float[] pcm, int length, double peakRms,
                             BooleanSupplier cancelled) {
        if (length < VoiceEngine.RATE / 4 || cancelled.getAsBoolean()) return false;
        // A very quiet microphone can be below the old entry threshold even
        // for a whole sentence. Retain the original thresholds on short taps.
        if (length >= VoiceEngine.RATE && peakRms < 0.007) {
            float[] prepared = SpeechSignal.prepare(pcm, length, true);
            if (prepared == null || cancelled.getAsBoolean()) return false;
            if (prepared != pcm) {
                pcm = prepared;
                peakRms = SpeechSignal.peakRms(prepared);
            }
        }
        if (peakRms < MIN_RMS) return false;
        // Check readability before giving the model path to the native loader.
        try (var model = assets.open(MODEL)) {
            if (model.read() == -1) return false;
            return detect(assets, pcm, length, peakRms, cancelled);
        } catch (IOException | RuntimeException | LinkageError error) {
            Log.w(VoiceRuntime.TAG, "Quiet speech check unavailable: " + error.getClass().getSimpleName());
            return false;
        }
    }

    private static boolean detect(AssetManager assets, float[] pcm, int length, double peakRms,
                                  BooleanSupplier cancelled) {
        var config = new VadModelConfig();
        config.setSampleRate(VoiceEngine.RATE);
        config.setNumThreads(1);
        var silero = config.getSileroVadModelConfig();
        silero.setModel(MODEL);
        silero.setWindowSize(WINDOW);
        silero.setThreshold(0.7f);
        silero.setMinSpeechDuration(0.25f);
        var vad = new Vad(assets, config);
        try {
            // Amplify only the detector's input. The original PCM remains available for recognition.
            float gain = detectorGain(pcm, length, peakRms);
            double minRms = Math.max(MIN_RMS, peakRms * 0.07);
            double minPower = WINDOW * minRms * minRms;
            float[] frame = new float[WINDOW];
            int activeWindows = 0;
            for (int offset = 0; offset < length && !cancelled.getAsBoolean(); offset += WINDOW) {
                int count = Math.min(WINDOW, length - offset);
                double power = 0;
                for (int i = 0; i < count; i++) {
                    float sample = pcm[offset + i];
                    frame[i] = sample * gain;
                    power += sample * sample;
                }
                Arrays.fill(frame, count, WINDOW, 0f);
                // One bit per 32 ms window. Isolated clicks can have loud peaks but sparse support.
                activeWindows = (activeWindows << 1) & WINDOW_MASK;
                if (power >= minPower) activeWindows |= 1;
                vad.acceptWaveform(frame);
                if (vad.isSpeechDetected() && Integer.bitCount(activeWindows) >= REQUIRED_WINDOWS) return true;
                while (!vad.empty()) vad.pop();
            }
            return false;
        } finally {
            vad.release();
        }
    }

    private static float detectorGain(float[] pcm, int length, double peakRms) {
        float usualGain = (float) Math.min(8.0, Math.max(1.0, 0.022 / peakRms));
        float quietGain = (float) Math.min(9.0, Math.max(1.0, 0.029 / peakRms));
        if (quietGain <= usualGain) return usualGain;

        // Require quieter gaps before using the extra gain. A steady background can
        // otherwise become speech-like to the detector after amplification.
        int quietWindowsNeeded = (length / WINDOW + 4) / 5;
        double quietPower = WINDOW * peakRms * peakRms / 64;
        for (int offset = 0; offset + WINDOW <= length; offset += WINDOW) {
            double power = 0;
            for (int i = offset; i < offset + WINDOW; i++) {
                float sample = pcm[i];
                power += sample * sample;
            }
            if (power <= quietPower && --quietWindowsNeeded == 0) return quietGain;
        }
        return usualGain;
    }
}
