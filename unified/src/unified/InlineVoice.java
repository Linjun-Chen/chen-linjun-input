// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.Manifest;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.osfans.trime.R;
import java.io.File;
import java.io.IOException;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import local.rime.ui.UiStyle;

/** Owns voice UI and an utterance within the current Trime input window. */
public final class InlineVoice {
    static final String CONTINUOUS = "continuous";
    static final String NORMALIZE_NUMBERS = "normalize_numbers";
    static final String MIXED_SPACING = "mixed_spacing";
    static final int SEGMENT_SECONDS = 60;
    static final int CONTINUOUS_SECONDS = 120;

    enum EndMode {
        SHORT(900), BALANCED(VoiceCapture.DEFAULT_PAUSE_MILLIS), LONG(3000), MANUAL(0);

        final int pauseMillis;

        EndMode(int pauseMillis) { this.pauseMillis = pauseMillis; }

        static EndMode read(SharedPreferences preferences) {
            if (!preferences.getBoolean("auto_stop", true)) return MANUAL;
            int pauseMillis = preferences.getInt("end_pause_millis", VoiceCapture.DEFAULT_PAUSE_MILLIS);
            for (EndMode mode : values()) {
                if (mode != MANUAL && mode.pauseMillis == pauseMillis) return mode;
            }
            return BALANCED;
        }

        void save(SharedPreferences preferences) {
            preferences.edit().putInt("end_pause_millis", pauseMillis)
                .putBoolean("auto_stop", this != MANUAL).apply();
        }
    }

    private enum State { READY, STARTING, RECORDING, DECODING, REVIEW, RETRY, UNAVAILABLE }

    private final InputMethodService service;
    private final Consumer<View> toolbar;
    private final BooleanSupplier composing;
    private final SharedPreferences preferences;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService recorder = Executors.newSingleThreadExecutor();
    private final VoiceRuntime runtime = VoiceRuntime.INSTANCE;
    private VoicePanel panel;
    private View keyboard;
    private int keyboardHeight;
    private int priorVisibility;
    private float priorAlpha;
    private int priorAccessibility;
    private boolean releaseToStop;
    private boolean shortUtterance;
    private VoiceCapture capture;
    private boolean attached;
    private File modelDirectory;
    private String language;
    private boolean autoStop;
    private boolean continuous;
    private boolean considerUsage;
    private String termRules = "";
    private ImeDiagnostics.Action diagnosticTake;
    private State state = State.READY;
    private DictationEditor.Draft draft;
    private final BitSet acceptedTerms = new BitSet();
    private boolean formatted;
    private boolean countedTerms;
    private boolean changing;
    private DictationRange origin;
    private DictationRange writtenRange;
    private String written;
    private InputConnection editorConnection;
    private EditorInfo editorInfo;
    private long finishAt;
    private long responseMs;
    private long firstMs;
    private float[] recording;
    private float[] formulaReviewAudio;
    private AudioTrack playback;
    private int playbackToken;
    private long deadline;
    private final Runnable countdown = this::updateCountdown;
    private final Runnable warmup = this::warmInBackground;
    private boolean warmupStarted;

    public InlineVoice(InputMethodService service, Consumer<View> toolbar, BooleanSupplier composing) {
        this.service = service;
        this.toolbar = toolbar;
        this.composing = composing;
        preferences = VoiceOptions.preferences(service);
    }

    private String t(String chinese, String english) { return UiLanguage.text(service, chinese, english); }

    public boolean open(View keyboardView, int visibleKeyboardHeight) {
        return open(keyboardView, visibleKeyboardHeight, false, false);
    }

    public boolean openShort(View keyboardView, int visibleKeyboardHeight, boolean hold) {
        return open(keyboardView, visibleKeyboardHeight, true, hold);
    }

    private boolean open(View keyboardView, int visibleKeyboardHeight, boolean shortMode, boolean hold) {
        if (panel != null) return false;
        close();
        if (!(keyboardView.getParent() instanceof FrameLayout)) return false;
        keyboard = keyboardView;
        keyboardHeight = visibleKeyboardHeight;
        editorConnection = service.getCurrentInputConnection();
        editorInfo = service.getCurrentInputEditorInfo();
        shortUtterance = shortMode;
        boolean sensitive = privateEditor();
        boolean allowed = hasMic();
        String selectedLanguage = VoiceOptions.language(service);
        File model = VoiceOptions.modelDirectory(service, selectedLanguage);
        if (!sensitive && model == null) {
            close();
            if (shortMode) {
                android.widget.Toast.makeText(service, t("请在语音设置中安装离线语音包", "Install the dictation pack in Voice settings"), android.widget.Toast.LENGTH_SHORT).show();
            } else {
                service.startActivity(Enhancements.settings(service, true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            return false;
        }
        if (shortMode && sensitive) {
            close();
            return false;
        }
        releaseToStop = hold && !sensitive && allowed;
        showPanel();
        panel.language(VoiceEngine.PARAKEET.equals(selectedLanguage) ? t("精准英语", "EN+")
            : "en".equals(selectedLanguage) ? t("英语", "EN")
            : "zh".equals(selectedLanguage) ? t("普通话", "ZH")
            : VoiceEngine.X_ASR.equals(selectedLanguage) ? t("中英增强", "Mixed+")
            : t("中英", "ZH/EN"));
        if (sensitive || !allowed) {
            show(State.UNAVAILABLE, sensitive ? t("此输入框不支持语音", "Dictation is unavailable in this field") : t("请先允许麦克风访问", "Allow microphone access to use dictation"));
            return false;
        }
        attached = true;
        modelDirectory = model;
        language = selectedLanguage;
        runtime.attach(modelDirectory, language);
        if (shortMode || preferences.getBoolean("start_on_tap", true)) startCapture();
        else show(State.READY, "");
        return true;
    }

    private boolean showPanel() {
        if (panel != null) return true;
        if (keyboard == null || !(keyboard.getParent() instanceof FrameLayout)) return false;
        FrameLayout inputArea = (FrameLayout) keyboard.getParent();
        priorVisibility = keyboard.getVisibility();
        priorAlpha = keyboard.getAlpha();
        priorAccessibility = keyboard.getImportantForAccessibility();
        panel = new VoicePanel(UiLanguage.contextFor(service), keyboardHeight, this::dismissPanel, this::recordOrStop);
        inputArea.addView(panel, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        if (releaseToStop) {
            // Preserve the existing touch target through ACTION_UP.
            keyboard.setAlpha(0f);
            keyboard.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        } else {
            keyboard.setVisibility(View.INVISIBLE);
        }
        panel.bringToFront();
        panel.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (panel == view && top != oldTop) inputArea.requestLayout();
        });
        return true;
    }

    public void releaseSpace(boolean canceled) {
        if (!releaseToStop || panel == null) return;
        releaseToStop = false;
        if (canceled) {
            close();
            return;
        }
        keyboard.setAlpha(priorAlpha);
        keyboard.setImportantForAccessibility(priorAccessibility);
        keyboard.setVisibility(View.INVISIBLE);
        if (capture != null && (state == State.STARTING || state == State.RECORDING)) recordOrStop();
    }

    public View currentPanel() { return panel; }

    public void scheduleWarmup() {
        if (warmupStarted || !preferences.contains("last_response_ms")
                || !preferences.getBoolean(VoiceOptions.PREPARE_IN_ADVANCE, true)) return;
        main.removeCallbacks(warmup);
        main.postDelayed(warmup, 1500);
    }

    private void warmInBackground() {
        if (panel != null || !service.isInputViewShown() || !hasMic()
                || !preferences.getBoolean(VoiceOptions.PREPARE_IN_ADVANCE, true)) return;
        EditorInfo editor = service.getCurrentInputEditorInfo();
        if (editor == null || passwordField(editor) || !personalEditor(editor)) return;
        KeyguardManager keyguard = service.getSystemService(KeyguardManager.class);
        if (keyguard != null && keyguard.isKeyguardLocked()) return;
        ActivityManager activity = service.getSystemService(ActivityManager.class);
        if (activity == null || activity.isLowRamDevice()) return;
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        activity.getMemoryInfo(memory);
        if (memory.lowMemory) return;
        String selected = VoiceOptions.language(service);
        File directory = VoiceOptions.modelDirectory(service, selected);
        if (directory != null) warmupStarted = runtime.preload(directory, selected);
    }

    public void trimIdleModel() {
        main.removeCallbacks(warmup);
        runtime.trimIdle();
    }

    public void close() {
        main.removeCallbacks(warmup);
        if (draft != null) toolbar.accept(null);
        hidePanel();
        clearDraft();
        keyboard = null;
        editorConnection = null;
        editorInfo = null;
        modelDirectory = null;
        language = null;
    }

    public void dismissPanel() {
        if (written == null || changing) {
            close();
        } else {
            hidePanel();
            showActions();
        }
    }

    private void hidePanel() {
        releaseToStop = false;
        stopPlayback();
        recording = null;
        if (attached) {
            attached = false;
            runtime.detach(language);
        }
        if (panel == null) return;
        ViewGroup parent = (ViewGroup) panel.getParent();
        if (parent != null) parent.removeView(panel);
        if (keyboard != null) {
            keyboard.setAlpha(priorAlpha);
            keyboard.setImportantForAccessibility(priorAccessibility);
            keyboard.setVisibility(priorVisibility);
        }
        panel = null;
    }

    public void dispose() {
        close();
        recorder.shutdown();
    }

    private boolean privateEditor() {
        EditorInfo editor = service.getCurrentInputEditorInfo();
        if (editor == null || editor.inputType == InputType.TYPE_NULL || editorConnection == null) return true;
        return passwordField(editor);
    }

    private static boolean passwordField(EditorInfo editor) {
        int kind = editor.inputType & InputType.TYPE_MASK_CLASS;
        int variant = editor.inputType & InputType.TYPE_MASK_VARIATION;
        return (kind == InputType.TYPE_CLASS_NUMBER && variant == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
            || (kind == InputType.TYPE_CLASS_TEXT && (variant == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variant == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variant == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD));
    }

    private boolean hasMic() {
        return service.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean personalEditor(EditorInfo editor) {
        return !PrivacyControls.INSTANCE.getEnabled() && proseEditor(editor)
            && (editor.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0;
    }

    private boolean proseEditor(EditorInfo editor) {
        if ((editor.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int variant = editor.inputType & InputType.TYPE_MASK_VARIATION;
        return variant != InputType.TYPE_TEXT_VARIATION_URI
            && variant != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            && variant != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            && (editor.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0;
    }

    private void recordOrStop() {
        if (capture == null) {
            startCapture();
        } else if (state == State.STARTING || state == State.RECORDING) {
            capture.requestStop();
            show(State.DECODING, "");
        }
    }

    private void startCapture() {
        if (panel == null || capture != null || privateEditor() || !hasMic()) return;
        EditorInfo editor = service.getCurrentInputEditorInfo();
        boolean prose = proseEditor(editor);
        boolean personal = personalEditor(editor);
        boolean practice = service.getPackageName().equals(editor.packageName);
        boolean useContext = (personal || practice && !PrivacyControls.INSTANCE.getEnabled())
            && preferences.getBoolean("context", true);
        boolean normalize = prose && preferences.getBoolean(NORMALIZE_NUMBERS, false);
        boolean mixedSpacing = prose && preferences.getBoolean(MIXED_SPACING, true);
        boolean mixedRecovery = preferences.getBoolean(VoiceOptions.MIXED_RECOVERY, false);
        String terms = prose && (personal || practice && !PrivacyControls.INSTANCE.getEnabled())
            ? preferences.getString("terms", "") : "";
        clearDraft();
        origin = composing.getAsBoolean() ? null : DictationConnection.read(editorConnection, DictationRange.CONTEXT);
        String prefix = useContext && origin != null ? origin.before() : "";
        continuous = !shortUtterance && preferences.getBoolean(CONTINUOUS, false);
        int maxSeconds = shortUtterance ? VoiceOptions.shortSeconds(preferences)
            : continuous ? CONTINUOUS_SECONDS : SEGMENT_SECONDS;
        int pauseMillis = continuous || releaseToStop ? 0
            : shortUtterance ? VoiceOptions.shortPause(preferences) : EndMode.read(preferences).pauseMillis;
        File model = modelDirectory;
        String selected = language;
        autoStop = pauseMillis > 0;
        considerUsage = personal;
        termRules = terms;
        VoiceCapture take = new VoiceCapture();
        capture = take;
        diagnosticTake = ImeDiagnostics.action();
        ImeDiagnostics.voiceStart(diagnosticTake);
        long requested = SystemClock.elapsedRealtime();
        show(State.STARTING, "");
        boolean keepListening = continuous;
        recorder.execute(() -> record(take, prefix, prose, terms, normalize, mixedSpacing, mixedRecovery,
            pauseMillis, requested, maxSeconds, keepListening, model, selected));
    }

    private void record(VoiceCapture take, String prefix, boolean prose, String terms, boolean normalize, boolean mixedSpacing,
            boolean mixedRecovery, int pauseMillis, long requested, int maxSeconds, boolean keepListening,
            File model, String language) {
        try {
            float[] samples = take.record(service.getAssets(), () -> {
                Log.i(VoiceRuntime.TAG, "Microphone ready in " + (SystemClock.elapsedRealtime() - requested) + " ms");
                main.post(() -> {
                    if (capture == take && state == State.STARTING) {
                        deadline = SystemClock.elapsedRealtime() + maxSeconds * 1000L;
                        show(State.RECORDING, "");
                        updateCountdown();
                    }
                });
            }, level -> main.post(() -> {
                if (capture == take && state == State.RECORDING && panel != null) panel.level(level);
            }), maxSeconds, pauseMillis);
            if (take.cancel) return;
            if (samples.length == 0) {
                finish(take, null, -1, null, t("没有听清", "No speech detected"));
                return;
            }
            main.post(() -> { if (capture == take) show(State.DECODING, ""); });
            if (model == null) throw new java.io.IOException("Dictation pack unavailable");
            runtime.decode(model, take, samples, prefix, keepListening, language, mixedRecovery, new VoiceRuntime.Result() {
                @Override public void decoded(String text, VoicePhraseHints.Suggestion hint, long firstMs) {
                    DictationEditor.Draft result = text.isEmpty() ? null
                        : DictationEditor.draft(text, prose ? hint : null, terms, prose, normalize, mixedSpacing);
                    finish(take, result, firstMs, samples, t("没有听清", "No speech detected"));
                }

                @Override public void failed() {
                    finish(take, null, -1, null, t("识别中断，请重试", "Transcription stopped. Try again."));
                }
            });
        } catch (IOException | RuntimeException | LinkageError error) {
            Log.e(VoiceRuntime.TAG, "Recording failed: " + error.getClass().getSimpleName());
            finish(take, null, -1, null, t("录音中断，请重试", "Recording stopped. Try again."));
        }
    }

    private void updateCountdown() {
        if (state != State.RECORDING || panel == null) return;
        long remaining = Math.max(0, deadline - SystemClock.elapsedRealtime());
        panel.secondsLeft((int) ((remaining + 999) / 1000));
        main.postDelayed(countdown, 1000);
    }

    private void finish(VoiceCapture take, DictationEditor.Draft result, long first, float[] samples, String error) {
        main.post(() -> {
            if (capture != take || panel == null || !sameEditor()) return;
            capture = null;
            draft = result;
            firstMs = first;
            finishAt = take.endedAt;
            responseMs = SystemClock.elapsedRealtime() - finishAt;
            if (result == null) {
                show(State.RETRY, error);
                return;
            }
            state = State.REVIEW;
            main.removeCallbacks(countdown);
            ImeDiagnostics.voiceResult(diagnosticTake, result.raw, result.formatted);
            if (!PrivacyControls.INSTANCE.getEnabled()) {
                recording = samples;
                if (personalEditor(editorInfo) && (VoiceOptions.energyReviewModel(service, language, result, samples.length) != null
                        || VoiceOptions.letterReviewModel(service, language, result, samples.length) != null
                        || (result.canReviewNumbers()
                            && VoiceEngine.supportsNumberReview(VoiceOptions.numberReviewLanguage(language), samples.length)
                            && VoiceOptions.numberReviewModel(service, modelDirectory, language) != null))) {
                    formulaReviewAudio = samples;
                }
                preferences.edit().putLong("last_response_ms", responseMs).putLong("last_first_ms", firstMs)
                    .remove("last_insert_ms").apply();
                if (considerUsage && !result.formulaSuggestion) {
                    for (VoicePhraseHints.Change suggestion : result.suggestions()) {
                        VoiceTermHistory.suggestion(preferences, suggestion.label());
                    }
                }
            }
            if (origin == null || origin.start() != origin.end()) {
                previewOriginal(true);
            } else if (proseEditor(editorInfo) && preferences.getBoolean("insert_on_stop", true)) {
                insertOriginal();
            } else {
                previewOriginal(false);
            }
        });
    }

    private void clearDraft() {
        main.removeCallbacks(countdown);
        if (capture != null) capture.cancel = true;
        capture = null;
        draft = null;
        recording = null;
        formulaReviewAudio = null;
        stopPlayback();
        diagnosticTake = null;
        acceptedTerms.clear();
        formatted = false;
        countedTerms = false;
        changing = false;
        origin = null;
        writtenRange = null;
        written = null;
    }

    private boolean sameEditor() {
        return editorConnection != null && editorInfo != null && service.getCurrentInputConnection() == editorConnection
            && service.getCurrentInputEditorInfo() == editorInfo && !privateEditor();
    }

    private boolean matches(DictationRange range) {
        return range != null && sameEditor() && !composing.getAsBoolean()
            && DictationConnection.matches(editorConnection, range);
    }

    private void insertOriginal() {
        if (changing || !sameEditor()) return;
        if (!matches(origin) || origin.start() != origin.end() || origin.afterReplacement(draft.raw) == null) {
            previewOriginal(true);
            return;
        }
        boolean sent;
        try {
            sent = editorConnection.commitText(draft.raw, 1);
        } catch (RuntimeException unavailable) {
            sent = false;
        }
        if (!sent) {
            previewOriginal(true);
            return;
        }
        verifyWrite(draft.raw, () -> {
            if (!PrivacyControls.INSTANCE.getEnabled()) {
                long inserted = SystemClock.elapsedRealtime() - finishAt;
                preferences.edit().putLong("last_insert_ms", inserted).apply();
                Log.i(VoiceRuntime.TAG, "Stop to result " + responseMs + " ms; stop to insert " + inserted + " ms");
            }
            ImeDiagnostics.commit(diagnosticTake, draft.raw, "voice");
        }, () -> previewOriginal(true));
    }

    private void replaceWritten(String text, Runnable onVerified) {
        if (changing || !sameEditor()) return;
        if (origin.afterReplacement(text) == null || !matches(writtenRange)) {
            writtenRange = null;
            showCopy(text);
            return;
        }
        if (!DictationConnection.replace(editorConnection, origin.start(), writtenRange.end(), text)) {
            writtenRange = null;
            showCopy(text);
            return;
        }
        verifyWrite(text, onVerified, () -> showCopy(text));
    }

    private void verifyWrite(String text, Runnable onVerified, Runnable onUnknown) {
        changing = true;
        if (panel != null) panel.waiting(t("核对输入框中的文字", "Checking editor text…"), "", this::dismissPanel);
        DictationEditor.Draft utterance = draft;
        DictationRange expected = origin.afterReplacement(text);
        main.post(() -> readBack(utterance, expected, text, onVerified, onUnknown, true));
    }

    private void readBack(DictationEditor.Draft utterance, DictationRange expected, String text,
            Runnable onVerified, Runnable onUnknown, boolean mayWait) {
        if (draft != utterance || !sameEditor()) return;
        if (matches(expected)) {
            changing = false;
            written = text;
            writtenRange = expected;
            onVerified.run();
            hidePanel();
            showActions();
        } else if (mayWait) {
            // Web editors sometimes publish a completed edit on a later frame. Retry only the read.
            main.postDelayed(() -> readBack(utterance, expected, text, onVerified, onUnknown, false), 120);
        } else {
            changing = false;
            writtenRange = null;
            onUnknown.run();
        }
    }

    private void showActions() {
        if (written == null || !sameEditor()) return;
        boolean canFormat = !formatted && (!draft.raw.equals(draft.formatted) || hasFormulaReviewAudio());
        boolean canRestore = !written.equals(draft.raw);
        int nextTerm = acceptedTerms.nextClearBit(0);
        boolean hasTerm = nextTerm < draft.suggestions().size()
            && !(formatted && draft.reheardFormula()) && !(draft.formulaSuggestion && !acceptedTerms.isEmpty());
        boolean reviewFormula = hasTerm && draft.formulaSuggestion;
        if (!canFormat && !canRestore && !hasTerm) {
            close();
            return;
        }
        Context localized = UiLanguage.contextFor(service);
        UiStyle style = new UiStyle(localized);
        LinearLayout bar = new LinearLayout(localized);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        boolean canReplace = Build.VERSION.SDK_INT >= 34 && writtenRange != null;
        if (reviewFormula) {
            addAction(bar, style, t("整理", "Format"), () -> formatWithFormulaReview(() -> previewTerm(nextTerm)));
        } else if (canFormat) {
            addAction(bar, style, canReplace ? t("整理", "Format") : t("整理稿", "Draft"), () ->
                formatWithFormulaReview(this::formatWritten));
        }
        if (canRestore) {
            addAction(bar, style, canReplace ? t("换回原文", "Restore original") : t("原文", "Original"), () ->
                replaceWritten(draft.raw, () -> {
                    formatted = false;
                    acceptedTerms.clear();
                    ImeDiagnostics.voiceRawRestored();
                }));
        }
        if (hasTerm && !canFormat && !reviewFormula) {
            addAction(bar, style, t("术语建议", "Term suggestions"), () -> previewTerm(nextTerm));
        }
        bar.addView(style.icon(R.drawable.ic_outline_cancel_24, t("关闭听写操作", "Dismiss dictation actions"),
            style.control, style.ink, 12, this::close), new LinearLayout.LayoutParams(style.dp(44), -1));
        toolbar.accept(bar);
    }

    private void addAction(LinearLayout bar, UiStyle style, String title, Runnable action) {
        DictationEditor.Draft utterance = draft;
        Button button = style.button(title, false, () -> {
            if (draft == utterance && !changing) action.run();
        });
        button.setPadding(style.dp(3), 0, style.dp(3), 0);
        button.setTextSize(13);
        button.setMaxLines(2);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
        params.rightMargin = style.dp(4);
        bar.addView(button, params);
    }

    private void countTerms() {
        if (!countedTerms && considerUsage && !PrivacyControls.INSTANCE.getEnabled()) {
            countedTerms = true;
            VoiceTermHistory.applied(preferences, draft.raw, termRules);
        }
    }

    private void formatWritten() {
        if (draft.formatted.equals(written)) {
            formatted = true;
            hidePanel();
            showActions();
            return;
        }
        replaceWritten(draft.formatted, () -> {
            formatted = true;
            countTerms();
        });
    }

    private boolean hasFormulaReviewAudio() {
        return formulaReviewAudio != null && personalEditor(editorInfo);
    }

    private void formatWithFormulaReview(Runnable format) {
        float[] samples = formulaReviewAudio;
        formulaReviewAudio = null;
        if (!sameEditor()) return;
        if (samples == null || !personalEditor(editorInfo) || PrivacyControls.INSTANCE.getEnabled()) {
            format.run();
            return;
        }
        reviewFormula(samples, true, format);
    }

    private void reviewFormula(float[] samples, boolean tryAlternate, Runnable format) {
        DictationEditor.Draft utterance = draft;
        File energyModel = tryAlternate ? VoiceOptions.energyReviewModel(service, language, utterance, samples.length) : null;
        File reviewDirectory = energyModel;
        if (reviewDirectory == null && tryAlternate) {
            reviewDirectory = VoiceOptions.letterReviewModel(service, language, utterance, samples.length);
        }
        boolean alternateReview = reviewDirectory != null;
        String reviewLanguage = VoiceOptions.numberReviewLanguage(language);
        if (alternateReview) {
            reviewLanguage = energyModel != null ? VoiceEngine.PARAKEET : VoiceEngine.X_ASR;
        } else if (utterance.canReviewNumbers()
                && VoiceEngine.supportsNumberReview(reviewLanguage, samples.length)) {
            reviewDirectory = VoiceOptions.numberReviewModel(service, modelDirectory, language);
        }
        if (reviewDirectory == null || !showPanel()) {
            format.run();
            return;
        }
        changing = true;
        panel.waiting(alternateReview ? t("正在复听算式", "Checking the formula…")
            : t("正在复听数字", "Checking spoken numbers…"), "", this::dismissPanel);
        File multiplierModel = !alternateReview && utterance.canReviewMultiplier()
            ? Enhancements.numberReviewDirectory(service) : null;
        java.util.function.Function<String, DictationEditor.Draft> review;
        boolean retryWithAdjustedTail;
        if (energyModel != null) {
            review = utterance::withEnergyUnitReview;
            retryWithAdjustedTail = false;
        } else if (alternateReview) {
            review = utterance::withLetterScriptReview;
            retryWithAdjustedTail = utterance.canReviewFractionWithPaddedTail();
        } else {
            review = utterance::withNumberReview;
            retryWithAdjustedTail = utterance.canReviewWithShorterTail();
        }
        runtime.reviewNumber(reviewDirectory, reviewLanguage, samples, multiplierModel, retryWithAdjustedTail,
            heard -> review.apply(heard).reheardFormula(), heard -> main.post(() -> {
            if (draft != utterance) return;
            changing = false;
            if (!sameEditor()) {
                close();
                return;
            }
            boolean reviewAllowed = personalEditor(editorInfo) && !PrivacyControls.INSTANCE.getEnabled();
            if (reviewAllowed) draft = review.apply(heard);
            if (draft.reheardFormula()) previewTerm(0);
            else if (reviewAllowed && alternateReview && utterance.canReviewNumbers()) reviewFormula(samples, false, format);
            else format.run();
        }));
    }

    private String manualNote() {
        return t("请把稿件粘贴到合适的位置。", "Paste the draft where you want it.");
    }

    private void previewOriginal(boolean copyOnly) {
        String duration = String.format(java.util.Locale.ROOT, t("本次 %.2f 秒", "Ready in %.2f s"), responseMs / 1000.0);
        boolean offerDraft = hasFormulaReviewAudio() || (copyOnly && !draft.formatted.equals(draft.raw));
        boolean offerTerms = copyOnly && !offerDraft && !draft.suggestions().isEmpty();
        boolean offerFormula = copyOnly && draft.formulaSuggestion;
        String alternate = offerFormula ? t("整理", "Format") : offerDraft ? t("查看整理稿", "View draft")
            : offerTerms ? t("术语建议", "Term suggestions") : t("重说", "Retry");
        Runnable onAlternate = offerFormula ? () -> formatWithFormulaReview(() -> previewTerm(0))
            : offerDraft ? () -> formatWithFormulaReview(() -> showCopy(draft.formatted))
            : offerTerms ? () -> previewTerm(0) : this::startCapture;
        panel.review(t("听写原稿", "Original dictation"), draft.raw, copyOnly ? manualNote() : duration,
            recording == null ? null : this::playRecording, alternate, onAlternate,
            copyOnly ? t("复制原稿", "Copy original") : t("插入原稿", "Insert original"),
            copyOnly ? () -> copy(draft.raw) : this::insertOriginal);
    }

    private void previewTerm(int index) {
        if (!sameEditor() || !showPanel()) return;
        boolean formulaChoice = draft.formulaSuggestion && draft.suggestions().size() > 1;
        BitSet selection = draft.formulaSuggestion ? new BitSet() : (BitSet) acceptedTerms.clone();
        selection.set(index);
        String revised = draft.withAcceptedTerms(selection);
        int next = acceptedTerms.nextClearBit(index + 1);
        if (next >= draft.suggestions().size()) next = acceptedTerms.nextClearBit(0);
        int nextIndex = next;
        boolean canReplace = Build.VERSION.SDK_INT >= 34 && matches(writtenRange);
        state = State.REVIEW;
        String change = draft.suggestions().get(index).label();
        String title = draft.numberSuggestion ? t("核对数字", "Review number")
            : draft.letterSuggestion ? t("核对算式", "Review formula")
            : draft.formulaSuggestion ? t("公式建议", "Formula suggestion") : t("术语建议", "Term suggestion");
        if (formulaChoice) {
            title = String.format(java.util.Locale.ROOT, t("建议 %d/%d", "Suggestion %d/%d"),
                index + 1, draft.suggestions().size());
            change = t("看清建议稿后再采用。", "Check the preview before applying.");
        }
        String alternate = formulaChoice ? t("下一条建议", "Next suggestion")
            : draft.numberSuggestion ? t("保留原数字", "Keep original number")
            : draft.letterSuggestion ? t("保留原稿", "Keep original")
            : t("下一条", "Next");
        Runnable onAlternate = draft.reheardFormula() && !formulaChoice ? () -> {
            if (canReplace) formatWritten();
            else showCopy(draft.formatted);
        } : nextIndex == index ? null : () -> previewTerm(nextIndex);
        panel.review(title, revised, canReplace ? change : change + " · " + manualNote(),
            null, alternate, onAlternate,
            canReplace ? t("采用这条建议", "Apply this suggestion") : t("复制建议稿", "Copy suggested draft"),
            canReplace ? () -> replaceWritten(revised, () -> {
                acceptedTerms.set(index);
                formatted = true;
                if (!draft.formulaSuggestion) countTerms();
            }) : () -> copy(revised));
    }

    private void showCopy(String text) {
        if (!sameEditor() || !showPanel()) return;
        state = State.REVIEW;
        boolean original = draft.raw.equals(text);
        int nextTerm = acceptedTerms.nextClearBit(0);
        boolean offerTerm = !original && nextTerm < draft.suggestions().size();
        panel.review(original ? t("听写原稿", "Original dictation") : t("听写整理稿", "Formatted draft"),
            text.isEmpty() ? t("整理后没有文字", "No text remains after formatting") : text, manualNote(),
            null, t("查看原文", "View original"), original ? null : () -> showCopy(draft.raw),
            draft.formulaSuggestion ? t("公式建议", "Formula suggestion") : t("术语建议", "Term suggestions"),
            offerTerm ? () -> previewTerm(nextTerm) : null,
            t("复制并返回", "Copy and return"), text.isEmpty() ? null : () -> copy(text));
    }

    private void copy(String text) {
        if (!sameEditor() || text.isEmpty()) return;
        ClipboardManager clipboard = service.getSystemService(ClipboardManager.class);
        if (clipboard == null) return;
        ClipData clip = ClipData.newPlainText(t("听写稿", "Dictation draft"), text);
        PersistableBundle privacy = new PersistableBundle();
        privacy.putBoolean("android.content.extra.IS_SENSITIVE", true);
        clip.getDescription().setExtras(privacy);
        clipboard.setPrimaryClip(clip);
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(service, t("已复制听写稿", "Dictation draft copied"), Toast.LENGTH_SHORT).show();
        }
        dismissPanel();
    }

    private void playRecording() {
        if (recording == null || PrivacyControls.INSTANCE.getEnabled()) return;
        stopPlayback();
        int token = playbackToken;
        float[] samples = recording;
        recorder.execute(() -> {
            short[] pcm = new short[samples.length];
            for (int index = 0; index < samples.length; index++) pcm[index] = (short) (samples[index] * 32767);
            AudioTrack track = null;
            try {
                track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(VoiceEngine.RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length * 2).build();
                if (track.write(pcm, 0, pcm.length) != pcm.length) throw new IllegalStateException("Playback buffer");
                AudioTrack ready = track;
                main.post(() -> {
                    if (playbackToken != token || !service.isInputViewShown()) {
                        ready.release();
                        return;
                    }
                    try {
                        ready.play();
                        playback = ready;
                        main.postDelayed(() -> { if (playback == ready) stopPlayback(); }, 100L + 1000L * pcm.length / VoiceEngine.RATE);
                    } catch (RuntimeException error) {
                        ready.release();
                        if (panel != null && state == State.REVIEW) playbackFailed();
                    }
                });
            } catch (RuntimeException error) {
                if (track != null) track.release();
                main.post(() -> {
                    if (playbackToken == token && panel != null && state == State.REVIEW) playbackFailed();
                });
            }
        });
    }

    private void playbackFailed() {
        Toast.makeText(service, t("试听失败，听写稿仍可使用", "Playback failed. The draft is available."), Toast.LENGTH_SHORT).show();
    }

    private void stopPlayback() {
        playbackToken++;
        if (playback != null) {
            playback.release();
            playback = null;
        }
    }

    private void show(State next, String problem) {
        state = next;
        if (next != State.RECORDING) main.removeCallbacks(countdown);
        if (panel == null) return;
        switch (next) {
            case READY: panel.microphone(t("点麦克风开始", "Tap the microphone to start"), "", false, false, null); break;
            case STARTING: panel.microphone(t("正在打开麦克风…", "Starting the microphone…"), "", true, false, this::close); break;
            case RECORDING: panel.microphone(t("正在听", "Listening"), releaseToStop ? t("松开空格开始识别", "Release the spacebar to transcribe") : continuous ? t("连续录音 · 点停止识别", "Continuous recording · Tap Stop to transcribe") :
                autoStop ? t("说完停一下，或点停止", "Pause or tap Stop when finished") : t("说完点停止", "Tap Stop when finished"), true, true, this::close); break;
            case DECODING: panel.waiting(t("在手机上识别", "Transcribing on your phone"), this::close); break;
            case RETRY: panel.error(problem, t("重说", "Retry"), this::startCapture); break;
            case UNAVAILABLE:
                panel.error(problem, t("打开语音设置", "Open voice settings"), !privateEditor() && !hasMic() ? () -> {
                    close();
                    service.startActivity(new Intent(service, UnifiedSettingsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("voice", true));
                } : null);
                break;
        }
    }
}
