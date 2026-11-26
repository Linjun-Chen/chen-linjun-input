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
    private enum State { IDLE, LOADING, READY, FAILED }
    private volatile State status = State.IDLE;

    private VoiceRuntime() { worker.setRemoveOnCancelPolicy(true); }

    synchronized void attach(AssetManager assets) {
        attach(assets, "auto");
    }

    synchronized void attach(AssetManager assets, String language) {
        if (++panels != 1) return;
        if (unload != null) unload.cancel(false);
        unload = null;
        warmModel(assets, language);
    }

    private void warmModel(AssetManager assets, String language) {
        worker.execute(() -> {
            try {
                if (engine.isLoaded(language)) Log.i(TAG, "Model reused");
                else ensureLoaded(assets, language);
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
            status = State.IDLE;
            Log.i(TAG, "Idle model released");
        }
    }

    interface Result {
        void decoded(String text, VoicePhraseHints.Suggestion suggestion, long firstMs);
        void failed();
    }

    String state(AssetManager assets) {
        return state(assets, false);
    }

    String state(AssetManager assets, boolean english) {
        switch (status) {
            case LOADING: return english ? "Loading" : "加载中";
            case READY: return english ? "Ready" : "已就绪";
            case FAILED: return english ? "Could not load" : "加载失败";
            default: break;
        }
        try {
            if (Arrays.asList(assets.list("speech")).contains("model.int8.onnx")) {
                return english ? "Installed · loads on demand" : "已内置 · 按需加载";
            }
        } catch (IOException error) {
            // An unreadable asset listing is reported as missing.
        }
        return english ? "Missing" : "缺失";
    }

    void decode(AssetManager assets, VoiceCapture take, float[] samples, String prefix, boolean continuous, Result result) {
        decode(assets, take, samples, prefix, continuous, "auto", false, result);
    }

    void decode(AssetManager assets, VoiceCapture take, float[] samples, String prefix, boolean continuous,
            String language, boolean mixedRecovery, Result result) {
        worker.execute(() -> {
            if (take.cancel) return;
            try {
                ensureLoaded(assets, language);
                if (take.cancel) return;
                long started = SystemClock.elapsedRealtime();
                StringBuilder text = new StringBuilder();
                long firstMs = -1;
                int segments = 0;
                int from = 0;
                do {
                    if (take.cancel) return;
                    int to = continuous ? SpeechSegments.end(samples, from, VoiceEngine.RATE) : samples.length;
                    float[] segment = from == 0 && to == samples.length ? samples : Arrays.copyOfRange(samples, from, to);
                    String part = mixedRecovery && !continuous
                        ? engine.decodeWithLanguageRecovery(assets, segment) : engine.decode(segment);
                    segments++;
                    if (!part.isEmpty()) {
                        if (firstMs < 0) firstMs = SystemClock.elapsedRealtime() - take.endedAt;
                        appendSegment(text, part, language);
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

    private static void appendSegment(StringBuilder text, String part, String language) {
        if (text.length() != 0) {
            int last = text.codePointBefore(text.length());
            boolean english = "en".equals(language)
                || (!"zh".equals(language) && Character.UnicodeScript.of(last) == Character.UnicodeScript.LATIN
                    && Character.UnicodeScript.of(part.codePointAt(0)) == Character.UnicodeScript.LATIN);
            if ("。！？.!?，,：:\n".indexOf(last) < 0) {
                text.append(english ? ". " : "。");
            } else if (english || (".!?,:".indexOf(last) >= 0
                && Character.UnicodeScript.of(part.codePointAt(0)) == Character.UnicodeScript.LATIN)) {
                if (last != '\n') text.append(' ');
            }
        }
        text.append(part);
    }

    private void ensureLoaded(AssetManager assets, String language) throws IOException {
        if (engine.isLoaded(language)) return;
        long started = SystemClock.elapsedRealtime();
        status = State.LOADING;
        try {
            engine.prepare(assets, language);
            status = State.READY;
        } catch (IOException | RuntimeException | LinkageError error) {
            status = State.FAILED;
            throw error;
        }
        Log.i(TAG, "Model loaded in " + (SystemClock.elapsedRealtime() - started) + " ms");
    }
}
