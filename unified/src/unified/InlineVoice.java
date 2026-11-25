// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.Manifest;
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
import android.os.SystemClock;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns voice UI and an utterance within the current Trime input window. */
public final class InlineVoice {
    static final String REMEMBER_CORRECTIONS = "remember_corrections";
    static final String CORRECTIONS = "accepted_term_corrections";
    static final String CONTINUOUS = "continuous";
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
    private VoiceCapture capture;
    private boolean attached;
    private boolean autoStop;
    private boolean continuous;
    private boolean considerUsage;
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

    public InlineVoice(InputMethodService service) {
        this.service = service;
        preferences = service.getSharedPreferences("unified_voice", Context.MODE_PRIVATE);
    }

    public boolean open(View keyboardView, int visibleKeyboardHeight) {
        if (panel != null) return false;
        if (!(keyboardView.getParent() instanceof FrameLayout)) return false;
        FrameLayout inputArea = (FrameLayout) keyboardView.getParent();
        keyboard = keyboardView;
        priorVisibility = keyboard.getVisibility();
        editorConnection = service.getCurrentInputConnection();
        panel = new VoicePanel(service, visibleKeyboardHeight, this::close, this::recordOrStop);
        inputArea.addView(panel, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        keyboard.setVisibility(View.INVISIBLE);
        panel.bringToFront();
        panel.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (panel == view && top != oldTop) inputArea.requestLayout();
        });
        if (privateEditor() || !hasMic()) {
            show(State.UNAVAILABLE, privateEditor() ? "此输入框不支持语音" : "请先允许麦克风访问");
            return false;
        }
        attached = true;
        runtime.attach(service.getAssets());
        if (preferences.getBoolean("start_on_tap", true)) startCapture();
        else show(State.READY, "");
        return true;
    }

    public View currentPanel() { return panel; }

    public void close() {
        if (panel == null) return;
        clearDraft();
        if (attached) {
            attached = false;
            runtime.detach();
        }
        ViewGroup parent = (ViewGroup) panel.getParent();
        if (parent != null) parent.removeView(panel);
        if (keyboard != null) keyboard.setVisibility(priorVisibility);
        panel = null;
        keyboard = null;
        editorConnection = null;
    }

    public void dispose() {
        close();
        recorder.shutdown();
    }

    private boolean privateEditor() {
        EditorInfo editor = service.getCurrentInputEditorInfo();
        if (editor == null || editor.inputType == InputType.TYPE_NULL || editorConnection == null) return true;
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
        boolean tidy = prose && preferences.getBoolean("polish", false);
        String terms = prose && (personal || practice) ? preferences.getString("terms", "") : "";
        Set<String> remembered = personal && preferences.getBoolean(REMEMBER_CORRECTIONS, false)
            ? new HashSet<>(preferences.getStringSet(CORRECTIONS, Collections.emptySet())) : Collections.emptySet();
        CharSequence initial = useContext && Build.VERSION.SDK_INT >= 30 ? editor.getInitialTextBeforeCursor(96, 0) : null;
        String fallback = initial == null ? "" : initial.toString();
        InputConnection connection = editorConnection;
        clearDraft();
        continuous = preferences.getBoolean(CONTINUOUS, false);
        int maxSeconds = continuous ? CONTINUOUS_SECONDS : SEGMENT_SECONDS;
        int pauseMillis = continuous ? 0 : EndMode.read(preferences).pauseMillis;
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
            pauseMillis, requested, maxSeconds, keepListening));
    }

    private void record(VoiceCapture take, InputConnection connection, boolean useContext, String fallback,
            boolean prose, String terms, Set<String> remembered, boolean tidy, int pauseMillis, long requested,
            int maxSeconds, boolean keepListening) {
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
                finish(take, null, "", null, -1, null, "没有听清");
                return;
            }
            main.post(() -> { if (capture == take) show(State.DECODING, ""); });
            String prefix = useContext ? nearbyText(connection, fallback) : "";
            if (take.cancel) return;
            runtime.decode(service.getAssets(), take, samples, prefix, keepListening, new VoiceRuntime.Result() {
                @Override public void decoded(String text, VoicePhraseHints.Suggestion hint, long firstMs) {
                    if (!prose) hint = null;
                    DictationEditor.Draft result = text.isEmpty() ? null
                        : DictationEditor.draft(text, hint, terms, tidy, remembered);
                    String example = hint != null && result != null && result.suggested != null ? hint.example : "";
                    String alternate = !tidy && prose && result != null
                        ? DictationEditor.draft(text, hint, terms, true, remembered).formatted : null;
                    finish(take, result, example, alternate, firstMs, samples, "没有听清");
                }

                @Override public void failed() { finish(take, null, "", null, -1, null, "识别中断，请重试"); }
            });
        } catch (IOException | RuntimeException | LinkageError error) {
            Log.e(VoiceRuntime.TAG, "Recording failed: " + error.getClass().getSimpleName());
            finish(take, null, "", null, -1, null, "录音中断，请重试");
        }
    }

    private void updateCountdown() {
        if (state != State.RECORDING || panel == null) return;
        long remaining = Math.max(0, deadline - SystemClock.elapsedRealtime());
        panel.secondsLeft((int) ((remaining + 999) / 1000));
        main.postDelayed(countdown, 1000);
    }

    private void finish(VoiceCapture take, DictationEditor.Draft result, String example, String alternate,
            long first, float[] samples, String error) {
        main.post(() -> {
            if (capture != take || panel == null) return;
            capture = null;
            draft = result;
            polished = alternate;
            suggestionExample = example;
            firstMs = first;
            finishAt = take.endedAt;
            responseMs = SystemClock.elapsedRealtime() - finishAt;
            if (result == null) {
                show(State.RETRY, error);
                return;
            }
            EditorInfo editor = service.getCurrentInputEditorInfo();
            ImeDiagnostics.voiceResult(diagnosticTake, result.raw, result.formatted);
            if (considerUsage && !PrivacyControls.INSTANCE.getEnabled()) VoiceTermHistory.suggestion(preferences, example);
            recording = !PrivacyControls.INSTANCE.getEnabled() ? samples : null;
            if (result.suggested == null && editor != null && proseEditor(editor)
                && preferences.getBoolean("insert_on_stop", true)) {
                state = State.REVIEW;
                insert();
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

    private void insert() {
        InputConnection connection = service.getCurrentInputConnection();
        if (panel == null || state != State.REVIEW || draft == null || connection != editorConnection || privateEditor()) return;
        String selected = selectedDraft();
        if (!connection.commitText(selected, 1)) {
            show(State.REVIEW, "写入失败，可以再试一次");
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
        close();
    }

    private boolean willRememberCorrection() {
        EditorInfo editor = service.getCurrentInputEditorInfo();
        return revision == Revision.SUGGESTED && draft != null && draft.rememberableRule != null
            && editor != null && personalEditor(editor) && preferences.getBoolean(REMEMBER_CORRECTIONS, false);
    }

    private void review(String problem) {
        List<Revision> options = new ArrayList<>(3);
        List<String> labels = new ArrayList<>(3);
        addRevision(options, labels, Revision.RAW, "原文");
        addRevision(options, labels, Revision.SUGGESTED, "术语建议");
        if (revision == Revision.FORMATTED) {
            addRevision(options, labels, Revision.FORMATTED, "已用术语");
        }
        addRevision(options, labels, Revision.POLISHED, "整理稿");
        addRevision(options, labels, Revision.FORMATTED, "已用术语");
        int selected = options.indexOf(revision);
        if (selected < 0) {
            String draftText = selectedDraft();
            for (int index = 0; index < options.size(); index++) {
                if (textFor(options.get(index)).equals(draftText)) { selected = index; break; }
            }
            if (selected < 0) selected = 0;
            revision = options.get(selected);
        }
        String term = revision == Revision.SUGGESTED && willRememberCorrection() ? " · 插入后记住更正" :
            suggestionExample.isEmpty() ? "" : " · " + suggestionExample;
        String duration = String.format(java.util.Locale.ROOT, "本次 %.2f 秒", responseMs / 1000.0);
        panel.review(selectedDraft(), duration + term, problem, labels.toArray(new String[0]), selected,
            index -> { revision = options.get(index); show(State.REVIEW, ""); },
            recording == null ? null : this::playRecording, this::startCapture, this::insert);
    }

    private void addRevision(List<Revision> options, List<String> labels, Revision option, String label) {
        String value = textFor(option);
        if (options.size() == 3 || value == null || options.stream().anyMatch(existing -> value.equals(textFor(existing)))) return;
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
                        if (panel != null && state == State.REVIEW) review("试听失败，可以直接插入文字");
                    }
                });
            } catch (RuntimeException error) {
                if (track != null) track.release();
                main.post(() -> {
                    if (playbackToken == token && panel != null && state == State.REVIEW) review("试听失败，可以直接插入文字");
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
            case READY: panel.microphone("点麦克风开始", "", false, false, null); break;
            case STARTING: panel.microphone("正在打开麦克风…", "", true, false, this::close); break;
            case RECORDING: panel.microphone("正在听", continuous ? "连续录音 · 点停止识别" :
                autoStop ? "说完停一下，或点停止" : "说完点停止", true, true, this::close); break;
            case DECODING: panel.waiting("在手机上识别", this::close); break;
            case REVIEW: review(problem); break;
            case RETRY: panel.error(problem, "重说", this::startCapture); break;
            case UNAVAILABLE:
                panel.error(problem, "打开语音设置", !privateEditor() && !hasMic() ? () -> {
                    close();
                    service.startActivity(new Intent(service, UnifiedSettingsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("voice", true));
                } : null);
                break;
        }
    }
}
