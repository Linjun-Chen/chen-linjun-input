// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.Manifest;
import android.app.ActivityManager;
import android.app.KeyguardManager;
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
import android.os.SystemClock;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;
import android.widget.FrameLayout;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import local.rime.ui.UiStyle;

/** Owns voice UI and an utterance within the current Trime input window. */
public final class InlineVoice {
    static final String REMEMBER_CORRECTIONS = "remember_corrections";
    static final String CORRECTIONS = "accepted_term_corrections";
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
    private enum Revision { FORMATTED, RAW, SUGGESTED, POLISHED }

    private final InputMethodService service;
    private final SharedPreferences preferences;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService recorder = Executors.newSingleThreadExecutor();
    private final VoiceRuntime runtime = VoiceRuntime.INSTANCE;
    private VoicePanel panel;
    private View keyboard;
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
    private boolean tidyOnStop;
    private String termRules = "";
    private ImeDiagnostics.Action diagnosticTake;
    private State state = State.READY;
    private DictationEditor.Draft draft;
    private Revision revision = Revision.FORMATTED;
    private String suggestionExample;
    private InputConnection editorConnection;
    private long finishAt;
    private long responseMs;
    private long firstMs;
    private String polished;
    private float[] recording;
    private AudioTrack playback;
    private int playbackToken;
    private long deadline;
    private final Runnable countdown = this::updateCountdown;
    private View undoButton;
    private int undoCursor = -1;
    private volatile long editorSelectionVersion;
    private final Runnable dismissUndo = this::clearUndo;
    private final Runnable warmup = this::warmInBackground;
    private boolean warmupStarted;

    public InlineVoice(InputMethodService service) {
        this.service = service;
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
        main.removeCallbacks(warmup);
        clearUndo();
        if (!(keyboardView.getParent() instanceof FrameLayout)) return false;
        FrameLayout inputArea = (FrameLayout) keyboardView.getParent();
        keyboard = keyboardView;
        priorVisibility = keyboard.getVisibility();
        priorAlpha = keyboard.getAlpha();
        priorAccessibility = keyboard.getImportantForAccessibility();
        editorConnection = service.getCurrentInputConnection();
        shortUtterance = shortMode;
        boolean sensitive = privateEditor();
        boolean allowed = hasMic();
        String selectedLanguage = VoiceOptions.language(service);
        File model = VoiceOptions.modelDirectory(service, selectedLanguage);
        if (!sensitive && model == null) {
            keyboard = null;
            editorConnection = null;
            if (shortMode) {
                android.widget.Toast.makeText(service, t("请在语音设置中安装离线语音包", "Install the dictation pack in Voice settings"), android.widget.Toast.LENGTH_SHORT).show();
            } else {
                service.startActivity(Enhancements.settings(service, true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            return false;
        }
        if (shortMode && sensitive) {
            keyboard = null;
            editorConnection = null;
            return false;
        }
        releaseToStop = hold && !sensitive && allowed;
        panel = new VoicePanel(UiLanguage.contextFor(service), visibleKeyboardHeight, this::close, this::recordOrStop);
        panel.language("en".equals(selectedLanguage) ? t("英语", "EN")
            : "zh".equals(selectedLanguage) ? t("普通话", "ZH")
            : VoiceEngine.X_ASR.equals(selectedLanguage) ? t("中英增强", "Mixed+")
            : t("中英", "ZH/EN"));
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
        clearUndo();
        if (panel == null) return;
        releaseToStop = false;
        clearDraft();
        if (attached) {
            attached = false;
            runtime.detach();
        }
        ViewGroup parent = (ViewGroup) panel.getParent();
        if (parent != null) parent.removeView(panel);
        if (keyboard != null) {
            keyboard.setAlpha(priorAlpha);
            keyboard.setImportantForAccessibility(priorAccessibility);
            keyboard.setVisibility(priorVisibility);
        }
        panel = null;
        keyboard = null;
        editorConnection = null;
        modelDirectory = null;
        language = null;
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

    private String nearbyText(InputConnection connection, String fallback) {
        try {
            CharSequence text = connection.getTextBeforeCursor(96, 0);
            return text == null ? fallback : text.subSequence(Math.max(0, text.length() - 96), text.length()).toString();
        } catch (RuntimeException unavailable) {
            return fallback;
        }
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
        boolean tidy = prose && preferences.getBoolean("polish", true);
        boolean normalize = prose && preferences.getBoolean(NORMALIZE_NUMBERS, false);
        boolean mixedSpacing = prose && preferences.getBoolean(MIXED_SPACING, true);
        boolean mixedRecovery = preferences.getBoolean(VoiceOptions.MIXED_RECOVERY, false);
        boolean autoInsert = prose && preferences.getBoolean("insert_on_stop", true);
        String terms = prose && (personal || practice) ? preferences.getString("terms", "") : "";
        Set<String> remembered = personal && preferences.getBoolean(REMEMBER_CORRECTIONS, true)
            ? new HashSet<>(preferences.getStringSet(CORRECTIONS, Collections.emptySet())) : Collections.emptySet();
        CharSequence initial = useContext && Build.VERSION.SDK_INT >= 30 ? editor.getInitialTextBeforeCursor(96, 0) : null;
        String fallback = initial == null ? "" : initial.toString();
        InputConnection connection = editorConnection;
        clearDraft();
        tidyOnStop = tidy;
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
        recorder.execute(() -> record(take, connection, useContext, fallback, prose, terms, remembered, tidy,
            normalize, mixedSpacing, mixedRecovery, autoInsert, pauseMillis, requested, maxSeconds, keepListening, model, selected));
    }

    private void record(VoiceCapture take, InputConnection connection, boolean useContext, String fallback,
            boolean prose, String terms, Set<String> remembered, boolean tidy, boolean normalize, boolean mixedSpacing,
            boolean mixedRecovery, boolean autoInsert, int pauseMillis, long requested, int maxSeconds, boolean keepListening,
            File model, String language) {
        try {
            float[] samples = take.record(() -> {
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
                finish(take, null, "", null, -1, null, t("没有听清", "No speech detected"), -1, -1);
                return;
            }
            main.post(() -> { if (capture == take) show(State.DECODING, ""); });
            String prefix = useContext ? nearbyText(connection, fallback) : "";
            if (take.cancel) return;
            if (model == null) throw new java.io.IOException("Dictation pack unavailable");
            runtime.decode(model, take, samples, prefix, keepListening, language, mixedRecovery, new VoiceRuntime.Result() {
                @Override public void decoded(String text, VoicePhraseHints.Suggestion hint, long firstMs) {
                    if (!prose) hint = null;
                    DictationEditor.Draft result = text.isEmpty() ? null
                        : DictationEditor.draft(text, hint, terms, tidy, normalize, mixedSpacing, remembered);
                    String example = hint != null && result != null && result.suggested != null ? hint.example : "";
                    String alternate = !tidy && prose && result != null
                        ? DictationEditor.draft(text, hint, terms, true, normalize, mixedSpacing, remembered).formatted : null;
                    long version = editorSelectionVersion;
                    int cursor = !take.cancel && autoInsert && result != null && result.suggested == null
                        && result.formatted.length() <= 4096 && !result.raw.equals(result.formatted)
                        ? restorableCursor(connection, "") : -1;
                    finish(take, result, example, alternate, firstMs, samples, t("没有听清", "No speech detected"), cursor, version);
                }

                @Override public void failed() { finish(take, null, "", null, -1, null, t("识别中断，请重试", "Transcription stopped. Try again."), -1, -1); }
            });
        } catch (IOException | RuntimeException | LinkageError error) {
            Log.e(VoiceRuntime.TAG, "Recording failed: " + error.getClass().getSimpleName());
            finish(take, null, "", null, -1, null, t("录音中断，请重试", "Recording stopped. Try again."), -1, -1);
        }
    }

    private void updateCountdown() {
        if (state != State.RECORDING || panel == null) return;
        long remaining = Math.max(0, deadline - SystemClock.elapsedRealtime());
        panel.secondsLeft((int) ((remaining + 999) / 1000));
        main.postDelayed(countdown, 1000);
    }

    private void finish(VoiceCapture take, DictationEditor.Draft result, String example, String alternate,
            long first, float[] samples, String error, int confirmedCursor, long selectionVersion) {
        main.post(() -> {
            if (capture != take || panel == null) return;
            capture = null;
            draft = result;
            polished = alternate;
            suggestionExample = example;
            firstMs = first;
            finishAt = take.endedAt;
            responseMs = SystemClock.elapsedRealtime() - finishAt;
            if (result == null || result.formatted.isEmpty()) {
                show(State.RETRY, result == null ? error : t("没有可插入的内容", "There is no text to insert"));
                return;
            }
            EditorInfo editor = service.getCurrentInputEditorInfo();
            ImeDiagnostics.voiceResult(diagnosticTake, result.raw, result.formatted);
            if (considerUsage && !PrivacyControls.INSTANCE.getEnabled()) VoiceTermHistory.suggestion(preferences, example);
            recording = !PrivacyControls.INSTANCE.getEnabled() ? samples : null;
            boolean wantsAutoInsert = result.suggested == null && editor != null && proseEditor(editor)
                && preferences.getBoolean("insert_on_stop", true);
            boolean unchanged = result.raw.equals(result.formatted);
            int cursor = selectionVersion == editorSelectionVersion ? confirmedCursor : -1;
            if (wantsAutoInsert && (unchanged || cursor >= 0)) {
                state = State.REVIEW;
                insert(cursor);
            } else {
                show(State.REVIEW, "");
                if (!PrivacyControls.INSTANCE.getEnabled()) {
                    preferences.edit().putLong("last_response_ms", responseMs).putLong("last_first_ms", firstMs)
                        .remove("last_insert_ms").apply();
                }
            }
        });
    }

    private void clearDraft() {
        main.removeCallbacks(countdown);
        if (capture != null) capture.cancel = true;
        capture = null;
        draft = null;
        polished = null;
        recording = null;
        stopPlayback();
        diagnosticTake = null;
        revision = Revision.FORMATTED;
        suggestionExample = "";
    }

    private String selectedDraft() {
        return textFor(revision);
    }

    private String textFor(Revision version) {
        switch (version) {
            case RAW: return draft.raw;
            case SUGGESTED: return draft.suggested;
            case POLISHED: return polished;
            default: return draft.formatted;
        }
    }

    private void insert() { insert(-1); }

    private void insert(int reversesFrom) {
        InputConnection connection = service.getCurrentInputConnection();
        if (panel == null || state != State.REVIEW || draft == null || connection != editorConnection || privateEditor()) return;
        String selected = selectedDraft();
        if (!connection.commitText(selected, 1)) {
            show(State.REVIEW, t("写入失败，可以再试一次", "Could not insert the text. Try again."));
            return;
        }
        if (!PrivacyControls.INSTANCE.getEnabled()) {
            long inserted = SystemClock.elapsedRealtime() - finishAt;
            preferences.edit().putLong("last_response_ms", responseMs).putLong("last_first_ms", firstMs)
                .putLong("last_insert_ms", inserted).apply();
            Log.i(VoiceRuntime.TAG, "Stop to result " + responseMs + " ms; stop to insert " + inserted + " ms");
        }
        ImeDiagnostics.commit(diagnosticTake, selected, "voice");
        if (considerUsage && revision != Revision.RAW && !PrivacyControls.INSTANCE.getEnabled()) {
            VoiceTermHistory.applied(preferences, draft.raw, termRules);
        }
        if (willRememberCorrection()) {
            Set<String> accepted = new HashSet<>(preferences.getStringSet(CORRECTIONS, Collections.emptySet()));
            if (accepted.add(draft.rememberableRule)) preferences.edit().putStringSet(CORRECTIONS, accepted).apply();
        }
        FrameLayout host = panel.getParent() instanceof FrameLayout ? (FrameLayout) panel.getParent() : null;
        String source = draft.raw;
        close();
        if (reversesFrom >= 0 && host != null) showUndo(host, connection, reversesFrom, selected, source);
    }

    private int restorableCursor(InputConnection connection, String suffix) {
        // Android 14 can replace the confirmed range in a single editor operation.
        if (Build.VERSION.SDK_INT < 34 || connection == null || suffix.length() > 4096) return -1;
        try {
            SurroundingText around = connection.getSurroundingText(suffix.length(), 0, 0);
            if (around == null || around.getOffset() < 0 || around.getSelectionStart() != around.getSelectionEnd()
                || around.getSelectionStart() < suffix.length()) return -1;
            int cursor = around.getSelectionStart();
            if (!suffix.contentEquals(around.getText().subSequence(cursor - suffix.length(), cursor))) return -1;
            return around.getOffset() + cursor;
        } catch (RuntimeException unavailable) {
            return -1;
        }
    }

    private void showUndo(FrameLayout host, InputConnection connection, int from, String inserted, String raw) {
        undoCursor = from + inserted.length();
        UiStyle style = new UiStyle(service);
        undoButton = style.button(t("换回原文", "Use original text"), true, () -> {
            int expected = undoCursor;
            clearUndo();
            if (service.getCurrentInputConnection() != connection || restorableCursor(connection, inserted) != expected) return;
            if (Build.VERSION.SDK_INT >= 34 && connection.replaceText(from, expected, raw, 1, null)) {
                ImeDiagnostics.voiceRawRestored();
            }
        });
        FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        host.addView(undoButton, layout);
        undoButton.setElevation(style.dp(8));
        undoButton.announceForAccessibility(t("已插入整理稿，可换回原文", "Formatted text inserted. You can restore the original."));
        main.postDelayed(dismissUndo, 8000);
    }

    public void selectionChanged(int start, int end, int composingStart) {
        editorSelectionVersion++;
        if (undoButton != null && (undoCursor != start || undoCursor != end || composingStart >= 0)) clearUndo();
    }

    private void clearUndo() {
        main.removeCallbacks(dismissUndo);
        if (undoButton != null && undoButton.getParent() instanceof ViewGroup) {
            ((ViewGroup) undoButton.getParent()).removeView(undoButton);
        }
        undoButton = null;
        undoCursor = -1;
    }

    private boolean willRememberCorrection() {
        EditorInfo editor = service.getCurrentInputEditorInfo();
        return revision == Revision.SUGGESTED && draft != null && draft.rememberableRule != null
            && editor != null && personalEditor(editor) && preferences.getBoolean(REMEMBER_CORRECTIONS, true);
    }

    private void review(String problem) {
        List<Revision> options = new ArrayList<>(3);
        List<String> labels = new ArrayList<>(3);
        addRevision(options, labels, Revision.RAW, t("原文", "Original"));
        addRevision(options, labels, Revision.SUGGESTED, t("术语建议", "Terms"));
        if (revision == Revision.FORMATTED) {
            addRevision(options, labels, Revision.FORMATTED, tidyOnStop ? t("整理", "Formatted") : t("已用术语", "Terms applied"));
        }
        addRevision(options, labels, Revision.POLISHED, t("整理", "Formatted"));
        addRevision(options, labels, Revision.FORMATTED, tidyOnStop ? t("整理", "Formatted") : t("已用术语", "Terms applied"));
        int selected = options.indexOf(revision);
        if (selected < 0) {
            String draftText = selectedDraft();
            for (int index = 0; index < options.size(); index++) {
                if (textFor(options.get(index)).equals(draftText)) { selected = index; break; }
            }
            if (selected < 0) selected = 0;
            revision = options.get(selected);
        }
        String term = revision == Revision.SUGGESTED && willRememberCorrection() ? t(" · 插入后记住更正", " · Remember correction on insert") :
            suggestionExample.isEmpty() ? "" : " · " + suggestionExample;
        String duration = String.format(java.util.Locale.ROOT, t("本次 %.2f 秒", "Ready in %.2f s"), responseMs / 1000.0);
        panel.review(selectedDraft(), duration + term, problem, labels.toArray(new String[0]), selected,
            index -> { revision = options.get(index); show(State.REVIEW, ""); },
            recording == null ? null : this::playRecording, this::startCapture, this::insert);
    }

    private void addRevision(List<Revision> options, List<String> labels, Revision option, String label) {
        String value = textFor(option);
        if (options.size() == 3 || value == null || value.isEmpty()
            || options.stream().anyMatch(existing -> value.equals(textFor(existing)))) return;
        options.add(option);
        labels.add(label);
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
                        if (panel != null && state == State.REVIEW) review(t("试听失败，可以直接插入文字", "Could not play this take. You can still insert the text."));
                    }
                });
            } catch (RuntimeException error) {
                if (track != null) track.release();
                main.post(() -> {
                    if (playbackToken == token && panel != null && state == State.REVIEW) review(t("试听失败，可以直接插入文字", "Could not play this take. You can still insert the text."));
                });
            }
        });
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
            case REVIEW: review(problem); break;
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
