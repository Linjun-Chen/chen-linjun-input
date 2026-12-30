// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Shares one recognizer across short visits to the voice keyboard. */
final class VoiceRuntime {
    static final String TAG = "RimeOfflineVoice";
    private static final long IDLE_SECONDS = 90;
    private static final long PRECISION_IDLE_SECONDS = 20;
    private static final long MANDARIN_IDLE_SECONDS = 12;
    static final VoiceRuntime INSTANCE = new VoiceRuntime();

    private final ScheduledThreadPoolExecutor worker = new ScheduledThreadPoolExecutor(1);
    private final ScheduledThreadPoolExecutor precisionWorker = new ScheduledThreadPoolExecutor(1);
    private final VoiceEngine engine = new VoiceEngine();
    // The precision worker owns the prepared recognizer and its scheduled release.
    private final VoiceEngine mandarinReader = new VoiceEngine();
    private ScheduledFuture<?> mandarinUnload;
    private final SpellingReader letterReader = new SpellingReader();
    private ScheduledFuture<?> spellingUnload;
    private ScheduledFuture<?> unload;
    private int panels;
    private enum State { IDLE, LOADING, READY, FAILED }
    private volatile State status = State.IDLE;

    private VoiceRuntime() {
        worker.setRemoveOnCancelPolicy(true);
        precisionWorker.setRemoveOnCancelPolicy(true);
        precisionWorker.setKeepAliveTime(10, TimeUnit.SECONDS);
        precisionWorker.allowCoreThreadTimeOut(true);
    }

    synchronized void attach(File directory, String language) {
        if (++panels != 1) return;
        if (unload != null) unload.cancel(false);
        unload = null;
        warmModel(directory, language);
    }

    synchronized boolean preload(File directory, String language) {
        if (VoiceEngine.PARAKEET.equals(language)) return false;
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

    synchronized void detach(String language) {
        if (--panels != 0) return;
        long idleSeconds = VoiceEngine.PARAKEET.equals(language) ? PRECISION_IDLE_SECONDS : IDLE_SECONDS;
        unload = worker.schedule(this::unloadWhenUnused, idleSeconds, TimeUnit.SECONDS);
    }

    synchronized void trimIdle() {
        discardPreparedMandarin();
        discardPreparedSpelling();
        if (panels != 0) return;
        if (unload != null) unload.cancel(false);
        unload = worker.schedule(this::unloadWhenUnused, 0, TimeUnit.SECONDS);
    }

    private synchronized void unloadWhenUnused() {
        if (panels != 0) return;
        unload = null;
        ShortVoiceCheck.releaseIdle();
        if (engine.isLoaded()) {
            engine.close();
            status = State.IDLE;
            Log.i(TAG, "Idle model released");
        }
    }

    interface Result {
        void decoded(String text, VoicePhraseHints.Suggestion suggestion, long firstMs);
        void failed();

        default boolean collectReviewAudio() { return false; }

        default void decodedWithReview(String text, VoicePhraseHints.Suggestion suggestion, long firstMs,
                VoiceReviewAudio audio) {
            audio.close();
            decoded(text, suggestion, firstMs);
        }
    }

    void prepareMandarin(File speech, BooleanSupplier active) {
        precisionWorker.execute(() -> {
            if (!active.getAsBoolean()) return;
            try {
                releaseSpelling();
                mandarinReader.prepare(speech, "auto");
                cancelMandarinUnload();
                if (active.getAsBoolean()) {
                    mandarinUnload = precisionWorker.schedule(() -> {
                        mandarinUnload = null;
                        mandarinReader.close();
                    }, MANDARIN_IDLE_SECONDS, TimeUnit.SECONDS);
                } else {
                    mandarinReader.close();
                }
            } catch (IOException | RuntimeException | LinkageError unavailable) {
                cancelMandarinUnload();
                mandarinReader.close();
                Log.w(TAG, "Mandarin recognizer preparation unavailable: " + unavailable.getClass().getSimpleName());
            }
        });
    }

    void discardPreparedMandarin() {
        precisionWorker.execute(() -> {
            cancelMandarinUnload();
            mandarinReader.close();
        });
    }

    private void cancelMandarinUnload() {
        if (mandarinUnload != null) mandarinUnload.cancel(false);
        mandarinUnload = null;
    }

    void reviewMandarin(File speech, File context, VoiceReviewAudio audio, BooleanSupplier active,
            Consumer<VoicePhraseHints.Change> result) {
        precisionWorker.execute(() -> {
            cancelMandarinUnload();
            VoicePhraseHints.Change change = null;
            try (audio) {
                change = audio.suggest(mandarinReader, speech, context, active);
            } catch (IOException | ai.onnxruntime.OrtException | RuntimeException | LinkageError unavailable) {
                Log.w(TAG, "Mandarin context review unavailable: " + unavailable.getClass().getSimpleName());
            }
            result.accept(change);
        });
    }

    void prepareSpelling(File directory, BooleanSupplier active) {
        precisionWorker.execute(() -> {
            if (!active.getAsBoolean()) return;
            cancelMandarinUnload();
            mandarinReader.close();
            cancelSpellingUnload();
            if (letterReader.prepare(directory, active)) {
                spellingUnload = precisionWorker.schedule(this::releaseSpelling, 12, TimeUnit.SECONDS);
            }
        });
    }

    private void cancelSpellingUnload() {
        if (spellingUnload != null) spellingUnload.cancel(false);
        spellingUnload = null;
    }

    private void releaseSpelling() {
        cancelSpellingUnload();
        letterReader.close();
    }

    void discardPreparedSpelling() {
        precisionWorker.execute(this::releaseSpelling);
    }

    void reviewSpelling(File directory, float[] samples, BooleanSupplier active, Consumer<String> result) {
        precisionWorker.execute(() -> {
            cancelSpellingUnload();
            cancelMandarinUnload();
            mandarinReader.close();
            result.accept(letterReader.review(directory, samples, active));
        });
    }

    void reviewNumber(File directory, String language, float[] samples, File multiplierModel,
            boolean retryWithAdjustedTail, BooleanSupplier active, Predicate<String> corroborates, Consumer<String> result) {
        worker.execute(() -> {
            if (!active.getAsBoolean()) return;
            String heard = multiplierModel == null ? ""
                : VoiceEngine.decodeNumberReview(multiplierModel, VoiceEngine.NUMBER_REVIEW, samples, false, corroborates, active);
            if (active.getAsBoolean() && (multiplierModel == null || !corroborates.test(heard))) {
                heard = VoiceEngine.decodeNumberReview(directory, language, samples, retryWithAdjustedTail, corroborates, active);
            }
            if (active.getAsBoolean()) result.accept(heard);
        });
    }

    void reviewIndependent(File directory, String language, File alternate, String alternateLanguage, float[] samples,
            boolean parallel, BooleanSupplier active, BiConsumer<String, String> result) {
        var lexical = CompletableFuture.supplyAsync(
            () -> readIndependently(directory, language, samples, active), worker);
        var independent = CompletableFuture.supplyAsync(
            () -> readIndependently(alternate, alternateLanguage, samples, active),
            parallel ? precisionWorker : worker);
        lexical.thenAcceptBoth(independent, (spoken, alternateText) -> {
            if (active.getAsBoolean()) result.accept(spoken, alternateText);
        });
    }

    void reviewGroupedMultiplier(File directory, String language, File numberModel, float[] samples,
            boolean parallel, BooleanSupplier active, Predicate<String> supportsOppositeOperator,
            BiConsumer<String, String> result) {
        AtomicBoolean waitingForAgreement = new AtomicBoolean(true);
        BooleanSupplier secondActive = () -> waitingForAgreement.get() && active.getAsBoolean();
        var first = CompletableFuture.supplyAsync(
            () -> readIndependently(directory, language, samples, active), worker);
        var second = parallel ? CompletableFuture.supplyAsync(
            () -> readIndependently(numberModel, VoiceEngine.NUMBER_REVIEW, samples, secondActive), precisionWorker)
            : null;
        first.thenAcceptAsync(spoken -> {
            if (!active.getAsBoolean()) {
                waitingForAgreement.set(false);
                return;
            }
            if (!supportsOppositeOperator.test(spoken)) {
                waitingForAgreement.set(false);
                result.accept(spoken, "");
            } else if (second == null) {
                String independent = readIndependently(numberModel, VoiceEngine.NUMBER_REVIEW, samples, active);
                if (active.getAsBoolean()) result.accept(spoken, independent);
            } else {
                second.thenAccept(independent -> {
                    if (active.getAsBoolean()) result.accept(spoken, independent);
                });
            }
        }, worker);
    }

    private static String readIndependently(File directory, String language, float[] samples, BooleanSupplier active) {
        if (!active.getAsBoolean()) return "";
        try {
            return VoiceEngine.decodeNumberReview(directory, language, samples, false, text -> false, active);
        } catch (RuntimeException | LinkageError unavailable) {
            Log.w(TAG, "Independent formula review unavailable: " + unavailable.getClass().getSimpleName());
            return "";
        }
    }

    void decode(File directory, VoiceCapture take, float[] samples, String prefix, boolean continuous,
            String language, boolean mixedRecovery, Result result) {
        worker.execute(() -> {
            if (take.cancel) return;
            try {
                ensureLoaded(directory, language);
                if (take.cancel) return;
                long started = SystemClock.elapsedRealtime();
                if (take.pauseBlocked != null && take.splitDraft && continuous && !mixedRecovery
                        && "auto".equals(language) && !result.collectReviewAudio()
                        && samples.length > 40 * VoiceEngine.RATE && samples.length <= 60 * VoiceEngine.RATE) {
                    take.splitDraft = false;
                    String draft = PauseDraft.read(samples, VoiceEngine.RATE, engine::decode, take.pauseBlocked);
                    if (take.cancel) return;
                    take.splitDraft = draft != null && !take.pauseBlocked.getAsBoolean();
                    String chosen = take.splitDraft ? draft : engine.decode(samples);
                    if (!take.cancel) deliver(result, chosen, prefix,
                        chosen.isEmpty() ? -1 : SystemClock.elapsedRealtime() - take.endedAt, null);
                    return;
                }
                if (take.bilingualBlocked != null && take.splitDraft && continuous && !mixedRecovery
                        && "auto".equals(language) && !result.collectReviewAudio()
                        && samples.length > 40 * VoiceEngine.RATE && samples.length <= 60 * VoiceEngine.RATE) {
                    take.splitDraft = false;
                    String whole = engine.decode(samples);
                    if (take.cancel) return;
                    String alternative = BilingualCheck.alternative(whole, () -> splitForComparison(take, samples),
                        take.bilingualBlocked);
                    if (take.cancel) return;
                    take.splitDraft = alternative != null && !take.bilingualBlocked.getAsBoolean();
                    String chosen = take.splitDraft ? alternative : whole;
                    if (!take.cancel) deliver(result, chosen, prefix,
                        chosen.isEmpty() ? -1 : SystemClock.elapsedRealtime() - take.endedAt, null);
                    return;
                }
                StringBuilder text = new StringBuilder();
                long firstMs = -1;
                int segments = 0;
                int from = 0;
                VoiceReviewAudio review = result.collectReviewAudio() ? new VoiceReviewAudio(samples, null) : null;
                boolean segmented = SpeechSegments.needsSegmentation(
                    samples.length, VoiceEngine.RATE, continuous,
                    VoiceEngine.X_ASR.equals(language) || VoiceEngine.PARAKEET.equals(language));
                do {
                    if (take.cancel) return;
                    int to = segmented ? SpeechSegments.end(samples, from, VoiceEngine.RATE) : samples.length;
                    float[] segment = from == 0 && to == samples.length ? samples : Arrays.copyOfRange(samples, from, to);
                    String part = mixedRecovery && !continuous
                        ? engine.decodeWithLanguageRecovery(directory, segment) : engine.decode(segment);
                    segments++;
                    if (!part.isEmpty()) {
                        if (firstMs < 0) firstMs = SystemClock.elapsedRealtime() - take.endedAt;
                        appendPart(text, part, review, from, segment.length);
                    }
                    from = to;
                } while (from < samples.length);
                String utterance = text.toString();
                Log.i(TAG, "Utterance decoded in " + (SystemClock.elapsedRealtime() - started) + " ms"
                    + " from " + (1000L * samples.length / VoiceEngine.RATE) + " ms of audio, " + segments + " segment(s)");
                if (!take.cancel) deliver(result, utterance, prefix, firstMs, review);
            } catch (IOException | RuntimeException | LinkageError error) {
                Log.e(TAG, "Decoding failed: " + error.getClass().getSimpleName());
                if (!take.cancel) result.failed();
            }
        });
    }

    private String splitForComparison(VoiceCapture take, float[] samples) {
        StringBuilder text = new StringBuilder();
        for (int from = 0; from < samples.length;) {
            if (take.cancel || take.bilingualBlocked.getAsBoolean()) return null;
            int to = SpeechSegments.end(samples, from, VoiceEngine.RATE);
            if (to <= from || to > samples.length) return null;
            SpeechSegments.appendPart(text, engine.decode(Arrays.copyOfRange(samples, from, to)));
            from = to;
        }
        return text.toString();
    }

    void decodeLong(File directory, VoiceCapture take, VoicePcmRecording audio, String prefix,
            String language, Result result) {
        worker.execute(() -> {
            VoiceReviewAudio review = result.collectReviewAudio() ? new VoiceReviewAudio(null, audio) : null;
            boolean handedOff = false;
            try {
                if (take.cancel) return;
                ensureLoaded(directory, language);
                long started = SystemClock.elapsedRealtime();
                long firstMs = -1;
                long from = 0;
                int segments = 0;
                StringBuilder text = new StringBuilder();
                while (!take.cancel && from < audio.frameCount()) {
                    float[] window = audio.window(from, SpeechSegments.MAX_LOOKAHEAD_SECONDS * VoiceEngine.RATE);
                    int end = SpeechSegments.end(window, 0, VoiceEngine.RATE);
                    int firstSignal = SpeechSegments.firstSignal(window, end);
                    if (firstSignal < end) {
                        int lastSignal = SpeechSegments.lastSignalEnd(window, firstSignal, end);
                        // A long run of digital silence can change recognition of the adjoining words.
                        // Keep ordinary pauses and every sample above the recognizer's silence floor.
                        int start = firstSignal >= VoiceEngine.RATE ? firstSignal : 0;
                        int stop = end - lastSignal >= VoiceEngine.RATE ? lastSignal : end;
                        float[] clip = start == 0 && stop == window.length
                            ? window : Arrays.copyOfRange(window, start, stop);
                        String part = engine.decode(clip);
                        if (!part.isEmpty()) {
                            if (firstMs < 0) firstMs = SystemClock.elapsedRealtime() - take.endedAt;
                            appendPart(text, part, review, from + start, clip.length);
                        }
                    }
                    from += end;
                    segments++;
                }
                if (take.cancel) return;
                String utterance = text.toString();
                Log.i(TAG, "Long dictation decoded in " + (SystemClock.elapsedRealtime() - started) + " ms, "
                    + (from / VoiceEngine.RATE) + " s of audio, " + segments + " segment(s)");
                handedOff = deliver(result, utterance, prefix, firstMs, review);
            } catch (IOException | RuntimeException | LinkageError error) {
                Log.e(TAG, "Long dictation decoding failed: " + error.getClass().getSimpleName());
                if (!take.cancel) result.failed();
            } finally {
                if (!handedOff) {
                    try {
                        audio.close();
                    } catch (IOException error) {
                        Log.w(TAG, "Could not close temporary dictation audio");
                    }
                }
            }
        });
    }

    private static void appendPart(StringBuilder text, String part, VoiceReviewAudio review, long frame, int length) {
        SpeechSegments.appendPart(text, part);
        if (review != null) review.add(part, text.length() - part.length(), frame, length);
    }

    private static boolean deliver(Result result, String utterance, String prefix, long firstMs, VoiceReviewAudio review) {
        var hints = VoicePhraseHints.suggest(utterance, prefix);
        if (review == null || review.isEmpty()) {
            result.decoded(utterance, hints, firstMs);
            return false;
        }
        result.decodedWithReview(utterance, hints, firstMs, review);
        return true;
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
