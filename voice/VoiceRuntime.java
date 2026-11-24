// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.res.AssetManager;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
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

    private VoiceRuntime() { worker.setRemoveOnCancelPolicy(true); }

    synchronized void attach(AssetManager assets) {
        if (++panels != 1) return;
        if (unload != null) unload.cancel(false);
        unload = null;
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
        unload = worker.schedule(engine::close, IDLE_SECONDS, TimeUnit.SECONDS);
    }

    interface Result {
        void decoded(String text, VoicePhraseHints.Suggestion suggestion);
        void failed();
    }

    void decode(AssetManager assets, VoiceCapture take, float[] samples, String prefix, Result result) {
        worker.execute(() -> {
            if (take.cancel) return;
            try {
                ensureLoaded(assets);
                if (take.cancel) return;
                long started = SystemClock.elapsedRealtime();
                String text = engine.decode(samples);
                Log.i(TAG, "Utterance decoded in " + (SystemClock.elapsedRealtime() - started) + " ms");
                if (!take.cancel) result.decoded(text, VoicePhraseHints.suggest(text, prefix));
            } catch (IOException | RuntimeException | LinkageError error) {
                Log.e(TAG, "Decoding failed: " + error.getClass().getSimpleName());
                if (!take.cancel) result.failed();
            }
        });
    }

    private void ensureLoaded(AssetManager assets) throws IOException {
        if (engine.isLoaded()) return;
        long started = SystemClock.elapsedRealtime();
        engine.prepare(assets);
        Log.i(TAG, "Model loaded in " + (SystemClock.elapsedRealtime() - started) + " ms");
    }
}
