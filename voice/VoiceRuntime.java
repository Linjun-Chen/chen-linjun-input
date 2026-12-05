// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;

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

    synchronized void attach(File directory, String language) {
        if (++panels != 1) return;
        if (unload != null) unload.cancel(false);
        unload = null;
        warmModel(directory, language);
    }

    synchronized boolean preload(File directory, String language) {
        if (panels != 0 || unload != null || status == State.LOADING || status == State.READY) return false;
        Log.i(TAG, "Preparing idle model");
        warmModel(directory, language);
        unload = worker.schedule(this::unloadWhenUnused, IDLE_SECONDS, TimeUnit.SECONDS);
        return true;
    }

    private void warmModel(File directory, String language) {
        worker.execute(() -> {
            try {
                if (engine.isLoaded(directory, language)) Log.i(TAG, "Model reused");
                else ensureLoaded(directory, language);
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

    void reviewNumber(File directory, String language, float[] samples, File multiplierModel,
            Predicate<String> corroborates, Consumer<String> result) {
        worker.execute(() -> {
            String heard = multiplierModel == null ? ""
                : VoiceEngine.decodeNumberReview(multiplierModel, VoiceEngine.NUMBER_REVIEW, samples);
            if (multiplierModel == null || !corroborates.test(heard)) {
                heard = VoiceEngine.decodeNumberReview(directory, language, samples);
            }
            result.accept(heard);
        });
    }

    void decode(File directory, VoiceCapture take, float[] samples, String prefix, boolean continuous,
            String language, boolean mixedRecovery, Result result) {
        worker.execute(() -> {
            if (take.cancel) return;
            try {
                ensureLoaded(directory, language);
                if (take.cancel) return;
                long started = SystemClock.elapsedRealtime();
                StringBuilder text = new StringBuilder();
                long firstMs = -1;
                int segments = 0;
                int from = 0;
                boolean segmented = SpeechSegments.needsSegmentation(
                    samples.length, VoiceEngine.RATE, continuous, VoiceEngine.X_ASR.equals(language));
                do {
                    if (take.cancel) return;
                    int to = segmented ? SpeechSegments.end(samples, from, VoiceEngine.RATE) : samples.length;
                    float[] segment = from == 0 && to == samples.length ? samples : Arrays.copyOfRange(samples, from, to);
                    String part = mixedRecovery && !continuous
                        ? engine.decodeWithLanguageRecovery(directory, segment) : engine.decode(segment);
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

    private void ensureLoaded(File directory, String language) throws IOException {
        if (engine.isLoaded(directory, language)) return;
        long started = SystemClock.elapsedRealtime();
        status = State.LOADING;
        try {
            engine.prepare(directory, language);
            status = State.READY;
        } catch (IOException | RuntimeException | LinkageError error) {
            status = State.FAILED;
            throw error;
        }
        Log.i(TAG, "Model loaded in " + (SystemClock.elapsedRealtime() - started) + " ms");
    }
}
