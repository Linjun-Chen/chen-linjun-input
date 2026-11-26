// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.res.AssetManager;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Shares one recognizer across short visits to the voice keyboard. */
final class VoiceRuntime {
    static final String TAG = "RimeOfflineVoice";
    private static final long IDLE_SECONDS = 90;
    static final VoiceRuntime INSTANCE = new VoiceRuntime();

    private final ScheduledThreadPoolExecutor worker = new ScheduledThreadPoolExecutor(1);
    private final VoiceEngine engine = new VoiceEngine();
    private ScheduledFuture<?> unload;
    private int panels;
    private volatile String status = "";

    private VoiceRuntime() { worker.setRemoveOnCancelPolicy(true); }

    synchronized void attach(AssetManager assets) {
        if (++panels != 1) return;
        if (unload != null) unload.cancel(false);
        unload = null;
        warmModel(assets);
    }

    private void warmModel(AssetManager assets) {
        worker.execute(() -> {
            try {
                if (engine.isLoaded()) Log.i(TAG, "Model reused");
                else ensureLoaded(assets);
            } catch (IOException | RuntimeException | LinkageError error) {
                Log.e(TAG, "Model load failed: " + error.getClass().getSimpleName());
            }
        });
    }

    synchronized void detach() {
        if (--panels != 0) return;
        unload = worker.schedule(this::unloadWhenUnused, IDLE_SECONDS, TimeUnit.SECONDS);
    }

    synchronized void trimIdle() {
        if (panels != 0) return;
        if (unload != null) unload.cancel(false);
        unload = worker.schedule(this::unloadWhenUnused, 0, TimeUnit.SECONDS);
    }

    private synchronized void unloadWhenUnused() {
        if (panels != 0) return;
        unload = null;
        if (engine.isLoaded()) {
            engine.close();
            status = "";
            Log.i(TAG, "Idle model released");
        }
    }

    interface Result {
        void decoded(String text, VoicePhraseHints.Suggestion suggestion, long firstMs);
        void failed();
    }

    String state(AssetManager assets) {
        if (!status.isEmpty()) return status;
        try {
            return Arrays.asList(assets.list("speech")).contains("model.int8.onnx") ? "已内置 · 按需加载" : "缺失";
        } catch (IOException error) {
            return "缺失";
        }
    }

    void decode(AssetManager assets, VoiceCapture take, float[] samples, String prefix, boolean continuous, Result result) {
        worker.execute(() -> {
            if (take.cancel) return;
            try {
                ensureLoaded(assets);
                if (take.cancel) return;
                long started = SystemClock.elapsedRealtime();
                StringBuilder text = new StringBuilder();
                long firstMs = -1;
                int segments = 0;
                int from = 0;
                do {
                    if (take.cancel) return;
                    int to = continuous ? SpeechSegments.end(samples, from, VoiceEngine.RATE) : samples.length;
                    String part = engine.decode(from == 0 && to == samples.length ? samples : Arrays.copyOfRange(samples, from, to));
                    segments++;
                    if (!part.isEmpty()) {
                        if (firstMs < 0) firstMs = SystemClock.elapsedRealtime() - take.endedAt;
                        if (text.length() != 0 && "。！？.!?，,：:\n".indexOf(text.charAt(text.length() - 1)) < 0) text.append('。');
                        text.append(part);
                    }
                    from = to;
                } while (from < samples.length);
                String utterance = text.toString();
                Log.i(TAG, "Utterance decoded in " + (SystemClock.elapsedRealtime() - started) + " ms"
                    + " from " + (1000L * samples.length / VoiceEngine.RATE) + " ms of audio, " + segments + " segment(s)");
                if (!take.cancel) result.decoded(utterance, VoicePhraseHints.suggest(utterance, prefix), firstMs);
            } catch (IOException | RuntimeException | LinkageError error) {
                Log.e(TAG, "Decoding failed: " + error.getClass().getSimpleName());
                if (!take.cancel) result.failed();
            }
        });
    }

    private void ensureLoaded(AssetManager assets) throws IOException {
        if (engine.isLoaded()) return;
        long started = SystemClock.elapsedRealtime();
        status = "加载中";
        try {
            engine.prepare(assets);
            status = "已就绪";
        } catch (IOException | RuntimeException | LinkageError error) {
            status = "加载失败";
            throw error;
        }
        Log.i(TAG, "Model loaded in " + (SystemClock.elapsedRealtime() - started) + " ms");
    }
}
