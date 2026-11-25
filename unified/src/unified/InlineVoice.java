// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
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
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns voice UI and an utterance within the current Trime input window. */
public final class InlineVoice {
    static final String REMEMBER_CORRECTIONS = "remember_corrections";
    static final String CORRECTIONS = "accepted_term_corrections";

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
    private enum Revision { FORMATTED, RAW, SUGGESTED }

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
    private ImeDiagnostics.Action diagnosticTake;
    private State state = State.READY;
    private DictationEditor.Draft draft;
    private Revision revision = Revision.FORMATTED;
    private String suggestionExample;
    private InputConnection editorConnection;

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
        return proseEditor(editor) && (editor.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0;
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
            capture.stop = true;
            show(State.DECODING, "");
        }
    }

    private void startCapture() {
        if (panel == null || capture != null || privateEditor() || !hasMic()) return;
        EditorInfo editor = service.getCurrentInputEditorInfo();
        boolean prose = proseEditor(editor);
        boolean personal = personalEditor(editor);
        boolean useContext = personal && preferences.getBoolean("context", true);
        boolean tidy = prose && preferences.getBoolean("polish", true);
        String terms = personal ? preferences.getString("terms", "") : "";
        Set<String> remembered = personal && preferences.getBoolean(REMEMBER_CORRECTIONS, false)
            ? new HashSet<>(preferences.getStringSet(CORRECTIONS, Collections.emptySet())) : Collections.emptySet();
        CharSequence initial = useContext && Build.VERSION.SDK_INT >= 30 ? editor.getInitialTextBeforeCursor(96, 0) : null;
        String fallback = initial == null ? "" : initial.toString();
        InputConnection connection = editorConnection;
        clearDraft();
        int pauseMillis = EndMode.read(preferences).pauseMillis;
        autoStop = pauseMillis > 0;
        VoiceCapture take = new VoiceCapture();
        capture = take;
        diagnosticTake = ImeDiagnostics.action();
        ImeDiagnostics.voiceStart(diagnosticTake);
        long requested = SystemClock.elapsedRealtime();
        show(State.STARTING, "");
        recorder.execute(() -> record(take, connection, useContext, fallback, prose, terms, remembered, tidy,
            pauseMillis, requested));
    }

    private void record(VoiceCapture take, InputConnection connection, boolean useContext, String fallback,
            boolean prose, String terms, Set<String> remembered, boolean tidy, int pauseMillis, long requested) {
        try {
            float[] samples = take.record(() -> {
                Log.i(VoiceRuntime.TAG, "Microphone ready in " + (SystemClock.elapsedRealtime() - requested) + " ms");
                main.post(() -> { if (capture == take && state == State.STARTING) show(State.RECORDING, ""); });
            }, level -> main.post(() -> {
                if (capture == take && state == State.RECORDING && panel != null) panel.level(level);
            }), 60, pauseMillis);
            if (take.cancel) return;
            if (samples.length == 0) {
                finish(take, null, "", "没有听清");
                return;
            }
            main.post(() -> { if (capture == take) show(State.DECODING, ""); });
            String prefix = useContext ? nearbyText(connection, fallback) : "";
            if (take.cancel) return;
            runtime.decode(service.getAssets(), take, samples, prefix, new VoiceRuntime.Result() {
                @Override public void decoded(String text, VoicePhraseHints.Suggestion hint) {
                    if (!prose) hint = null;
                    DictationEditor.Draft result = text.isEmpty() ? null
                        : DictationEditor.draft(text, hint, terms, tidy, remembered);
                    String example = hint != null && result != null && result.suggested != null ? hint.example : "";
                    finish(take, result, example, "没有听清");
                }

                @Override public void failed() { finish(take, null, "", "识别中断，请重试"); }
            });
        } catch (IOException | RuntimeException | LinkageError error) {
            Log.e(VoiceRuntime.TAG, "Recording failed: " + error.getClass().getSimpleName());
            finish(take, null, "", "录音中断，请重试");
        }
    }

    private void finish(VoiceCapture take, DictationEditor.Draft result, String example, String error) {
        main.post(() -> {
            if (capture != take || panel == null) return;
            capture = null;
            draft = result;
            suggestionExample = example;
            if (result != null) ImeDiagnostics.voiceResult(diagnosticTake, result.raw, result.formatted);
            show(result == null ? State.RETRY : State.REVIEW, result == null ? error : "");
            EditorInfo editor = service.getCurrentInputEditorInfo();
            if (result != null && result.suggested == null && editor != null && proseEditor(editor)
                && preferences.getBoolean("insert_on_stop", false)) insert();
        });
    }

    private void clearDraft() {
        if (capture != null) capture.cancel = true;
        capture = null;
        draft = null;
        diagnosticTake = null;
        revision = Revision.FORMATTED;
        suggestionExample = "";
    }

    private String selectedDraft() {
        switch (revision) {
            case RAW: return draft.raw;
            case SUGGESTED: return draft.suggested;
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
        ImeDiagnostics.commit(diagnosticTake, selected, "voice");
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
        boolean raw = revision == Revision.RAW;
        boolean suggested = revision == Revision.SUGGESTED;
        String heading = raw ? "原始转写" : suggested ? "术语建议" : "听写结果";
        String comparison = !raw && selectedDraft().equals(draft.raw) ? null : raw ? "查看整理稿" : "查看原文";
        String suggestion = draft.suggested == null ? null : suggested ? "还原整理稿" : "使用术语建议";
        String detail = suggested ? (willRememberCorrection() ? "插入后记住这条更正" : "") : suggestionExample;
        panel.review(heading, selectedDraft(), problem, detail, comparison,
            () -> { revision = raw ? Revision.FORMATTED : Revision.RAW; show(State.REVIEW, ""); },
            suggestion, () -> { revision = suggested ? Revision.FORMATTED : Revision.SUGGESTED; show(State.REVIEW, ""); },
            this::startCapture, this::insert);
    }

    private void show(State next, String problem) {
        state = next;
        if (panel == null) return;
        switch (next) {
            case READY: panel.microphone("点麦克风开始", "", false, false); break;
            case STARTING: panel.microphone("正在打开麦克风…", "", true, false); break;
            case RECORDING: panel.microphone("正在听", autoStop ? "说完停一下，或点停止" : "说完点停止", true, true); break;
            case DECODING: panel.waiting("在手机上识别"); break;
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
