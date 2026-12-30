// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import android.content.res.AssetManager;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Conservative preflight for a *finished* manual take. False only selects whole-take ASR.
 * No audio is shortened, skipped or edited. Never call on the UI thread.
 */
public final class SpeechCoverage {
    private static final String MODEL = "speech/silero_vad.onnx";
    private static final int RATE = 16_000;
    private static final int FRAME = 512;

    private SpeechCoverage() {}

    public static boolean supported(AssetManager assets, float[] pcm, int rate, boolean eligible,
            BooleanSupplier cancelled) {
        if (!eligible || rate != RATE || pcm == null || pcm.length <= 40*RATE || pcm.length > 60*RATE
                || cancelled.getAsBoolean()) return false;
        if (assets == null) return false;
        try (var stream = assets.open(MODEL)) {
            if (stream.read() < 0) return false;
            var config = new VadModelConfig();
            config.setSampleRate(rate);
            config.setNumThreads(1);
            var silero = config.getSileroVadModelConfig();
            silero.setModel(MODEL);
            silero.setWindowSize(FRAME);
            silero.setThreshold(.7f);
            silero.setMinSpeechDuration(.25f);
            var vad = new Vad(assets, config);
            try {
                // Require at least 15% speech support in each half, not a single loud event.
                int frames = (pcm.length + FRAME - 1) / FRAME;
                int half = frames / 2;
                int needed = (half * 15 + 99) / 100;
                int count = 0;
                float[] window = new float[FRAME];
                for (int i = 0; i < frames; i++) {
                    if (cancelled.getAsBoolean()) return false;
                    if (i == half) {
                        if (count < needed) return false;
                        count = 0;
                    }
                    int n = Math.min(FRAME, pcm.length - i*FRAME);
                    System.arraycopy(pcm, i*FRAME, window, 0, n);
                    Arrays.fill(window, n, FRAME, 0f);
                    vad.acceptWaveform(window);
                    if (vad.isSpeechDetected()) count++;
                    while (!vad.empty()) vad.pop();
                    if (i >= half && count >= needed) return !cancelled.getAsBoolean();
                }
                return false;
            } finally {
                vad.release();
            }
        } catch (IOException | LinkageError | RuntimeException unavailable) {
            return false;
        }
    }
}
