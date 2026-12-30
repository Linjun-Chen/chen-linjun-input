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
import com.osfans.trime.ime.core.TrimeInputMethodService;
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
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import local.rime.ui.UiStyle;

/** Owns voice UI, the active recording, and the editor receiving the draft. */
public final class InlineVoice {
    static final String LONG_LIMIT_SECONDS = "long_limit_seconds";
    static final String KEEP_WHEN_HIDDEN = "keep_recording_when_hidden";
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
            int fallback = preferences.contains("auto_stop") ? VoiceCapture.DEFAULT_PAUSE_MILLIS : 0;
            int pauseMillis = preferences.getInt("end_pause_millis", fallback);
            for (EndMode mode : values()) {
                if (mode.pauseMillis == pauseMillis) return mode;
            }
            return MANUAL;
        }

        void save(SharedPreferences preferences) {
            preferences.edit().putInt("end_pause_millis", pauseMillis)
                .putBoolean("auto_stop", this != MANUAL).apply();
        }
    }

    private enum State { READY, STARTING, RECORDING, PAUSING, PAUSED, DECODING, REVIEW, RETRY, UNAVAILABLE }

    private final TrimeInputMethodService service;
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
    private boolean reviewShortSound;
    private VoiceCapture capture;
    private LongDictationService.Session longSession;
    private boolean keepWhenHidden;
    private DictationTarget sourceTarget;
    private boolean needsManualInsert;
    private boolean copyDraftOnly;
    private View selectionPreview;
    private boolean commitUnconfirmed;
    // Only survives while verifying the one explicit commit. On reconnection
    // it may authorize a read-back, never a replacement or a second commit.
    private DictationRange pendingOrigin;
    private String pendingText;
    private boolean draftNoticeVisible;
    private String stateProblem = "";
    private VoiceCapture.Source retrySource;
    private boolean attached;
    private File modelDirectory;
    private String language;
    private boolean autoStop;
    private int captureLimitSeconds;
    private boolean considerUsage;
    private String termRules = "";
    private ImeDiagnostics.Action diagnosticTake;
    private State state = State.READY;
    private volatile DictationEditor.Draft draft;
    private DictationDraftActivity.Session draftEdit;
    private InlineDraftPad draftPad;
    private boolean sampleDraft;
    private String originalSpelling;
    private int writeAttempt;
    private boolean practiceReview;
    private boolean splitDraft;
    private float[] retrySamples;

    private String editedText;
    private final BitSet acceptedTerms = new BitSet();
    private boolean formatted;
    private boolean countedTerms;
    private boolean changing;
    private final DraftCheck reviewCheck = new DraftCheck();
    private volatile Object letterPreparation;
    private boolean spellingReviewed;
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
    private VoiceReviewAudio mandarinReviewAudio;
    private AudioTrack playback;
    private int playbackToken;
    private long segmentRequestedAt;
    private final Runnable countdown = this::updateCountdown;
    private int warmGeneration;
    private final Runnable warmup = () -> { warmGeneration++; warmInBackground(); };
    private final Runnable earlyWarmup = this::considerEarlyWarmup;

    public InlineVoice(TrimeInputMethodService service, Consumer<View> toolbar, BooleanSupplier composing) {
        this.service = service;
        this.toolbar = toolbar;
        this.composing = composing;
        preferences = VoiceOptions.preferences(service);
    }

    private String t(String chinese, String english) { return UiLanguage.text(service, chinese, english); }

    public boolean open(View keyboardView, int visibleKeyboardHeight) {
        return open(keyboardView, visibleKeyboardHeight, false, false);
    }

    /** The built-in lesson starts with a fixed draft, not a recording. */
    public boolean openPracticeDraft(View keyboardView, int visibleKeyboardHeight) {
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (info == null || !service.getPackageName().equals(info.packageName)
                || currentUid() != android.os.Process.myUid()
                || !ImeDiagnostics.MAIN_PRACTICE.equals(info.privateImeOptions)
                || PrivacyControls.INSTANCE.getEnabled() || passwordField(info)
                || (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
                || panel != null || draft != null || draftEdit != null || draftPad != null
                || capture != null || attached || changing || composing.getAsBoolean()
                || !(keyboardView.getParent() instanceof FrameLayout)) return false;
        InputConnection input = service.getCurrentInputConnection();
        if (input == null) return false;
        DictationRange here = DictationConnection.read(input, DictationRange.CONTEXT);
        if (here == null || !here.emptyField() || info != service.getCurrentInputEditorInfo()
                || input != service.getCurrentInputConnection()) return false;
        close();
        sampleDraft = true;
        keyboard = keyboardView;
        keyboardHeight = visibleKeyboardHeight;
        editorInfo = info;
        editorConnection = input;
        rememberSource(info);
        origin = here;
        releaseToStop = false;
        shortUtterance = false;
        language = "zh";
        draft = DictationEditor.draft(PracticeDraft.EXAMPLE, null, "", false);
        state = State.REVIEW;
        if (!sameEditor() || !belongsToSource() || !showPanel()) {
            close();
            return false;
        }
        showLanguage(language);
        previewOriginal(false);
        if (sampleDraft) PracticeDraft.INSTANCE.setShown(service, true);
        return sampleDraft;
    }

    public boolean openShort(View keyboardView, int visibleKeyboardHeight, boolean hold) {
        return open(keyboardView, visibleKeyboardHeight, true, hold);
    }

    private boolean open(View keyboardView, int visibleKeyboardHeight, boolean shortMode, boolean hold) {
        if (panel != null || draftPad != null) return false;
        if (keepsSession()) {
            if (!belongsToSource()) {
                explainOtherField(keyboardView, visibleKeyboardHeight);
                return false;
            }
            editorVisible(keyboardView, visibleKeyboardHeight);
            return !shortMode && panel != null;
        }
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
        showLanguage(selectedLanguage);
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

    private void showLanguage(String selected) {
        panel.language(VoiceEngine.PARAKEET.equals(selected) ? t("精准英语", "EN+")
            : "en".equals(selected) ? t("英语", "EN")
            : "zh".equals(selected) ? t("普通话", "ZH")
            : VoiceEngine.X_ASR.equals(selected) ? t("中英增强", "Mixed+")
            : t("中英", "ZH/EN"));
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
        cancelWarmup();
        if (!preferences.contains("last_response_ms") || !prepareVoiceModels()) return;
        main.postDelayed(warmup, OnDevicePerformance.STANDARD_MS);
        if (!"standard".equals(OnDevicePerformance.mode(service))) {
            main.postDelayed(earlyWarmup, OnDevicePerformance.EARLY_MS);
        }
    }

    private void cancelWarmup() {
        warmGeneration++;
        main.removeCallbacks(earlyWarmup);
        main.removeCallbacks(warmup);
    }

    private void considerEarlyWarmup() {
        // System-service queries stay off the input and recording threads. A trim,
        // editor change or ordinary warmup invalidates even a late reply.
        int generation = warmGeneration;
        Context app = service.getApplicationContext();
        try {
            ForkJoinPool.commonPool().execute(() -> {
                if (OnDevicePerformance.isFast(app)) main.post(() -> {
                    if (generation == warmGeneration && warmInBackground()) cancelWarmup();
                });
            });
        } catch (RejectedExecutionException unavailable) {
            // The ordinary delayed warmup remains scheduled.
        }
    }

    private boolean warmInBackground() {
        if (panel != null || keepsSession() || !service.isInputViewShown() || !hasMic()
                || !preferences.contains("last_response_ms") || !prepareVoiceModels()) return false;
        EditorInfo editor = service.getCurrentInputEditorInfo();
        if (editor == null || passwordField(editor) || !personalEditor(editor)) return false;
        KeyguardManager keyguard = service.getSystemService(KeyguardManager.class);
        if (keyguard != null && keyguard.isKeyguardLocked()) return false;
        if (!modelMemoryAvailable()) return false;
        String selected = VoiceOptions.language(service);
        File directory = VoiceOptions.modelDirectory(service, selected);
        return directory != null && runtime.preload(directory, selected);
    }

    private boolean modelMemoryAvailable() {
        ActivityManager activity = service.getSystemService(ActivityManager.class);
        if (activity == null || activity.isLowRamDevice()) return false;
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        activity.getMemoryInfo(memory);
        return !memory.lowMemory;
    }

    public void trimIdleModel() {
        cancelWarmup();
        runtime.trimIdle();
    }

    public void close() {
        cancelWarmup();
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
        if (sampleDraft) { close(); return; }
        if (reviewCheck.cancel()) {
            endSkippedCheck(false);
            return;
        }
        if (state == State.REVIEW && draft != null && written == null && !changing && sameEditor()) {
            // Return to typing without losing a reviewed draft or hiding the host.
            needsManualInsert = true;
            removePanel();
            Context context = UiLanguage.contextFor(service);
            UiStyle style = new UiStyle(context);
            LinearLayout bar = new LinearLayout(context);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            addAction(bar, style, t("继续编辑听写稿", "Resume draft"), () -> {
                if (!sameEditor() || !showPanel()) return;
                toolbar.accept(null);
                showLanguage(language);
                previewOriginal(copyDraftOnly || commitUnconfirmed);
            });
            addAction(bar, style, t("放弃稿件", "Discard draft"), () -> {
                if (!sameEditor() || !showPanel()) return;
                toolbar.accept(null);
                panel.review(t("放弃这份听写稿？", "Discard this draft?"), previewText(), "", null,
                    t("保留", "Keep"), this::showPendingDraft, t("放弃", "Discard"), this::close);
            });
            toolbar.accept(bar);
        } else if (keepsSession()) {
            editorHidden();
            service.requestHideSelf(0);
        } else if (written == null || changing) {
            close();
        } else {
            hidePanel();
            showActions();
        }
    }

    private boolean keepsSession() {
        if (keepWhenHidden && (capture != null || state == State.RETRY)) return true;
        return draft != null && written == null && (state == State.REVIEW || draftEdit != null || needsManualInsert);
    }

    public void editorHidden() {
        if (sampleDraft) { close(); return; }
        detachDraftPad(true);
        writeAttempt++;
        if (draft != null) toolbar.accept(null);
        if (!keepsSession()) {
            close();
            return;
        }
        needsManualInsert = true;
        // Checking speech has not written anything to the editor.
        commitUnconfirmed |= changing && !reviewCheck.checking() && written == null;
        reviewCheck.cancel();
        dropSpellingPreparation();
        changing = false;
        origin = null;
        removePanel();
        keyboard = null;
        editorInfo = null;
        editorConnection = null;
        if (state == State.REVIEW || state == State.RETRY) postDraftNotice();
    }

    public void editorVisible(View keyboardView, int height) {
        if (!keepsSession() || panel != null || draftPad != null || !belongsToSource()) return;
        keyboard = keyboardView;
        keyboardHeight = height;
        editorConnection = service.getCurrentInputConnection();
        editorInfo = service.getCurrentInputEditorInfo();
        if (privateEditor() || confirmOnReturn() || !showPanel()) return;
        toolbar.accept(null);
        showLanguage(language);
        clearDraftNotice();
        if (state == State.REVIEW) {
            previewOriginal(copyDraftOnly || commitUnconfirmed);
        } else {
            show(state, stateProblem);
        }
    }

    public void editorStarted(EditorInfo current) {
        cancelWarmup();
        if (current != null && DictationDraftActivity.EDITOR.equals(current.privateImeOptions)) return;
        if (draftEdit != null && draftEdit.getOpened() && draftEdit.getReview() != null) draftEdit.getReview().close();
        if (current == null || !ImeDiagnostics.MAIN_PRACTICE.equals(current.privateImeOptions)) {
            practiceReview = false;
            retrySamples = null;
        }
        // A focus event must never write anything. A returning user always
        // sees the retained draft and chooses where to insert it.
    }

    private int currentUid() {
        var binding = service.getCurrentInputBinding();
        return binding == null ? -1 : binding.getUid();
    }

    private void rememberSource(EditorInfo editor) {
        sourceTarget = new DictationTarget(editor.packageName, currentUid(), editor.fieldId, editor.fieldName);
    }

    private boolean belongsToSource() {
        EditorInfo current = service.getCurrentInputEditorInfo();
        return sourceTarget != null && current != null
            && !DictationDraftActivity.EDITOR.equals(current.privateImeOptions)
            && sourceTarget.matches(current.packageName, currentUid(), current.fieldId, current.fieldName);
    }

    // Triggered only by a deliberate mic gesture in a different field. Do not
    // reveal draft text or transfer it to another application on a focus change.
    private void explainOtherField(View keyboardView, int height) {
        EditorInfo current = service.getCurrentInputEditorInfo();
        if (current == null || current.inputType == InputType.TYPE_NULL || passwordField(current)
                || DictationDraftActivity.EDITOR.equals(current.privateImeOptions) || sourceTarget == null) return;
        DictationTarget previous = sourceTarget;
        if (state != State.REVIEW || draft == null || changing) {
            Toast.makeText(service, t("请回到原输入框继续听写", "Return to the original field to continue dictating."),
                Toast.LENGTH_SHORT).show();
            return;
        }
        var pending = draft;
        int night = service.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        var dialog = new android.app.AlertDialog.Builder(UiLanguage.contextFor(service),
                night == android.content.res.Configuration.UI_MODE_NIGHT_YES
                    ? android.R.style.Theme_DeviceDefault_Dialog_Alert : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
            .setTitle(t("还有一份听写稿", "Unfinished draft"))
            .setMessage(t("回到原输入框可以继续编辑。放弃后无法恢复。",
                "Return to the original field to keep editing. Discarding cannot be undone."))
            .setPositiveButton(t("保留", "Keep"), null)
            .setNegativeButton(t("放弃旧稿", "Discard draft"), (which, button) -> {
                if (sourceTarget == previous && draft == pending && current == service.getCurrentInputEditorInfo()) close();
            });
        if (previous.sameApp(current.packageName, currentUid())) {
            dialog.setNeutralButton(t("在这里预览", "Preview here"), (which, button) -> {
                if (sourceTarget != previous || draft != pending || current != service.getCurrentInputEditorInfo()
                        || !previous.sameApp(current.packageName, currentUid()) || passwordField(current)) return;
                rememberSource(current);
                pendingOrigin = null;
                pendingText = null;
                origin = null;
                needsManualInsert = true;
                editorVisible(keyboardView, height);
            });
        }
        service.showDialog(dialog.create());
    }

    private void postDraftNotice() {
        LongDictationService.draftNotice(service, true, draft != null);
        draftNoticeVisible = true;
    }

    private void clearDraftNotice() {
        if (!draftNoticeVisible) return;
        LongDictationService.draftNotice(service, false, false);
        draftNoticeVisible = false;
    }

    private void hidePanel() {
        recording = null;
        retrySamples = null;
        if (attached) {
            attached = false;
            runtime.detach(language);
        }
        removePanel();
    }

    private void removePanel() {
        selectionPreview = null;
        releaseToStop = false;
        main.removeCallbacks(countdown);
        stopPlayback();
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
        return DictationDraftActivity.EDITOR.equals(editor.privateImeOptions) || passwordField(editor);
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
        return editor != null && !PrivacyControls.INSTANCE.getEnabled() && proseEditor(editor)
            && (editor.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0;
    }

    private boolean mandarinReviewAllowed(EditorInfo editor) {
        return personalEditor(editor) || editor != null && !PrivacyControls.INSTANCE.getEnabled()
            && proseEditor(editor) && service.getPackageName().equals(editor.packageName)
            && ImeDiagnostics.MAIN_PRACTICE.equals(editor.privateImeOptions);
    }

    private boolean proseEditor(EditorInfo editor) {
        return VoiceOptions.proseField(editor.inputType)
            && (editor.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) == 0;
    }

    private void recordOrStop() {
        if (capture == null) {
            startCapture();
        } else if (state == State.STARTING || state == State.RECORDING || state == State.PAUSED || state == State.PAUSING) {
            capture.requestStop();
            show(State.DECODING, "");
        }
    }

    private void pauseCapture() {
        if (state != State.RECORDING || capture == null || shortUtterance) return;
        capture.requestPause();
        show(State.PAUSING, "");
    }

    private void resumeCapture() {
        if (state != State.PAUSED || capture == null) return;
        segmentRequestedAt = SystemClock.elapsedRealtime();
        show(State.STARTING, "");
        capture.resume();
    }

    private void startCapture() {
        startCapture(VoiceOptions.microphoneSource(preferences));
    }

    static int longLimitSeconds(SharedPreferences preferences) {
        int saved = preferences.getInt(LONG_LIMIT_SECONDS, 0);
        return saved == SEGMENT_SECONDS || saved == CONTINUOUS_SECONDS ? saved : 0;
    }

    private void startCapture(VoiceCapture.Source source) {
        if (sampleDraft) return;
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
        int maxSeconds = shortUtterance ? VoiceOptions.shortSeconds(preferences) : longLimitSeconds(preferences);
        practiceReview = practice && ImeDiagnostics.MAIN_PRACTICE.equals(editor.privateImeOptions)
            && !shortUtterance && maxSeconds == 0 && !mixedRecovery && "auto".equals(language)
            && mandarinReviewAllowed(editor) && !PrivacyControls.INSTANCE.getBlocksHistory();
        captureLimitSeconds = maxSeconds;
        int pauseMillis = releaseToStop ? 0
            : shortUtterance ? VoiceOptions.shortPause(preferences) : EndMode.read(preferences).pauseMillis;
        File model = modelDirectory;
        String selected = language;
        boolean collectReview = mandarinReviewAllowed(editor) && VoiceEngine.X_ASR.equals(selected) && mandarinReviewEnabled()
            && Enhancements.mandarinReviewDirectory(service) != null && Enhancements.speechDirectory(service) != null;
        autoStop = pauseMillis > 0;
        int practiceMode = practiceReview && !autoStop
            ? PracticeDecoding.capture(service.getPackageName(), preferences.getInt(PracticeDecoding.KEY, 0),
                true, VoiceOptions.insertOnStop(preferences, false))
            : PracticeDecoding.OFF;
        considerUsage = personal;
        termRules = terms;
        VoiceCapture take = new VoiceCapture(source);
        if (shortUtterance && preferences.getBoolean(VoiceOptions.CHECK_SHORT_SOUND, true)) {
            take.shortCheck = new ShortVoiceCheck();
        }
        capture = take;
        keepWhenHidden = !shortUtterance && preferences.getBoolean(KEEP_WHEN_HIDDEN, true);
        rememberSource(editor);
        diagnosticTake = ImeDiagnostics.action();
        segmentRequestedAt = SystemClock.elapsedRealtime();
        show(State.STARTING, "");
        Runnable start = () -> recorder.execute(() -> record(take, prefix, prose, terms, normalize, mixedSpacing,
            mixedRecovery, pauseMillis, maxSeconds, model, selected, collectReview, practiceMode));
        if (keepWhenHidden) startForegroundCapture(take, start);
        else start.run();
    }

    private void startForegroundCapture(VoiceCapture take, Runnable start) {
        longSession = new LongDictationService.Session(new LongDictationService.Controls() {
            @Override public void ready() { if (capture == take) start.run(); }
            @Override public void interrupted() { foregroundInterrupted(take); }
            @Override public void pause() { pauseCapture(); }
            @Override public void resume() { resumeCapture(); }
            @Override public void finish() { recordOrStop(); }
            @Override public void cancel() { close(); }
        });
        try {
            LongDictationService.start(service, longSession);
        } catch (RuntimeException denied) {
            Log.w(VoiceRuntime.TAG, "Long dictation start denied: " + denied.getClass().getSimpleName());
            foregroundInterrupted(take);
        }
    }

    private void foregroundInterrupted(VoiceCapture take) {
        if (capture != take) return;
        take.requestCancel();
        capture = null;
        longSession = null;
        show(State.RETRY, t("系统中断了后台听写。请打开键盘后重试。", "Android stopped background dictation. Reopen the keyboard and retry."));
        if (panel == null) postDraftNotice();
    }

    private void record(VoiceCapture take, String prefix, boolean prose, String terms, boolean normalize, boolean mixedSpacing,
            boolean mixedRecovery, int pauseMillis, int maxSeconds, File model, String language, boolean collectReview,
            int practiceMode) {
        Runnable started = () -> main.post(() -> {
            if (capture == take && state == State.STARTING) {
                Log.i(VoiceRuntime.TAG, "Microphone ready in " + (SystemClock.elapsedRealtime() - segmentRequestedAt) + " ms");
                show(State.RECORDING, "");
            }
        });
        Runnable paused = () -> main.post(() -> {
            if (capture == take && state == State.PAUSING) show(State.PAUSED, "");
        });
        VoiceCapture.Level volume = level -> main.post(() -> {
            if (capture == take && state == State.RECORDING && panel != null) panel.level(level);
        });
        VoicePcmRecording audio = null;
        try {
            if (take.cancel) return;
            if (model == null) throw new IOException("Dictation pack unavailable");
            float[] samples;
            if (maxSeconds == 0) {
                audio = new VoicePcmRecording(service.getCacheDir(), VoiceEngine.RATE, pauseMillis);
                boolean silenced = take.recordToFile(audio, started, paused, volume);
                if (take.cancel) return;
                if (take.rejection != null) {
                    finish(take, null, -1, null, captureProblem(take.rejection));
                    return;
                }
                decoding(take);
                if (audio.frameCount() > (long) CONTINUOUS_SECONDS * VoiceEngine.RATE) {
                    runtime.decodeLong(model, take, audio, prefix, language,
                        decodingResult(take, null, prose, prefix, terms, normalize, mixedSpacing, collectReview));
                    audio = null; // The recognizer owns the open recording.
                    return;
                }
                var buffer = audio.readBuffered(CONTINUOUS_SECONDS, () -> take.cancel);
                samples = take.bufferedSamples(buffer, service.getAssets(), silenced);
            } else {
                samples = take.record(service.getAssets(), started, paused, volume, maxSeconds, pauseMillis);
            }
            if (take.cancel) return;
            if (samples.length == 0) {
                finish(take, null, -1, null, captureProblem(take.rejection));
                return;
            }
            decoding(take);
            boolean continuous = maxSeconds > SEGMENT_SECONDS
                || samples.length > SEGMENT_SECONDS * VoiceEngine.RATE;
            if (!continuous && practiceMode != PracticeDecoding.OFF) {
                BooleanSupplier blocked = () -> take.cancel || PrivacyControls.INSTANCE.getBlocksHistory();
                take.splitDraft = PracticeDecoding.split(practiceMode,
                    () -> DraftRoute.decide(service.getPackageName(), language, true, false,
                        samples, VoiceEngine.RATE, blocked),
                    () -> practiceMode == PracticeDecoding.PAUSES
                        ? QuickCoverage.supported(service.getAssets(), samples, VoiceEngine.RATE, true, blocked)
                        : SpeechCoverage.supported(service.getAssets(), samples, VoiceEngine.RATE, true, blocked),
                    blocked);
                if (take.splitDraft && practiceMode == PracticeDecoding.BILINGUAL) take.bilingualBlocked = blocked;
                if (take.splitDraft && practiceMode == PracticeDecoding.PAUSES) take.pauseBlocked = blocked;
            }
            if (take.cancel) return;
            runtime.decode(model, take, samples, prefix, continuous || take.splitDraft, language, mixedRecovery,
                decodingResult(take, samples, prose, prefix, terms, normalize, mixedSpacing, collectReview));
        } catch (IOException | RuntimeException | LinkageError error) {
            Log.e(VoiceRuntime.TAG, "Recording failed: " + error.getClass().getSimpleName());
            finish(take, null, -1, null, t("录音中断，请重试", "Recording stopped. Try again."));
        } finally {
            if (audio != null) {
                try {
                    audio.close();
                } catch (IOException error) {
                    Log.w(VoiceRuntime.TAG, "Could not close temporary dictation audio");
                }
            }
        }
    }

    private void decoding(VoiceCapture take) {
        main.post(() -> { if (capture == take) show(State.DECODING, ""); });
    }

    private VoiceRuntime.Result decodingResult(VoiceCapture take, float[] samples, boolean prose,
            String prefix, String terms, boolean normalize, boolean mixedSpacing, boolean collectReview) {
        return new VoiceRuntime.Result() {
            @Override public boolean collectReviewAudio() {
                return collectReview && !PrivacyControls.INSTANCE.getEnabled();
            }

            @Override public void decoded(String text, VoicePhraseHints.Suggestion hint, long firstMs) {
                decodedWithReview(text, hint, firstMs, null);
            }

            @Override public void decodedWithReview(String text, VoicePhraseHints.Suggestion hint, long firstMs,
                    VoiceReviewAudio reviewAudio) {
                if (prose && preferences.getBoolean(VoiceOptions.JOIN_LETTERS, true)) {
                    String joined = SpokenLetters.join(text, terms);
                    if (!joined.equals(text)) {
                        take.originalSpelling = text;
                        text = joined;
                        hint = VoicePhraseHints.suggest(text, prefix);
                        // Case-only edits keep the same UTF-16 offsets.
                        if (!joined.equalsIgnoreCase(take.originalSpelling)) {
                            if (reviewAudio != null) reviewAudio.close();
                            reviewAudio = null;
                        }
                    }
                }
                DictationEditor.Draft result = text.isEmpty() ? null
                    : DictationEditor.draft(text, prose ? hint : null, terms, prose, normalize, mixedSpacing);
                if (result == null) Log.i(VoiceRuntime.TAG, "Recognizer returned no text, source=" + take.source);
                finish(take, result, firstMs, samples,
                    t("录音已完成，模型没识别出文字。", "Recording finished. The model produced no text."), reviewAudio);
            }

            @Override public void failed() {
                finish(take, null, -1, null, t("识别中断，请重试", "Transcription stopped. Try again."));
            }
        };
    }

    private String captureProblem(VoiceCapture.Rejection rejection) {
        switch (rejection) {
            case SILENCED:
                return t("系统暂停了麦克风收音。请检查麦克风访问后重试。",
                    "Android paused the microphone. Check microphone access and retry.");
            case TOO_SHORT:
                return releaseToStop ? t("录音太短。看到「正在听」后再说，等说完再松手。",
                    "Recording was too short. Wait for Listening and release after speaking.")
                    : t("录音太短。看到「正在听」后再开始说。", "Recording was too short. Wait for Listening before speaking.");
            case NO_FRAMES:
                return t("麦克风没有送来音频。", "No audio arrived from the microphone.");
            case NO_SIGNAL:
                return t("没有收到麦克风声音。", "The recording had no microphone signal.");
            case NO_SPEECH:
                return t("这段录音里没检测到人声。", "No speech was detected in this recording.");
            default:
                throw new AssertionError(rejection);
        }
    }

    private void updateCountdown() {
        if (state != State.RECORDING || panel == null || capture == null) return;
        panel.recordingTime(capture.elapsedSeconds(), captureLimitSeconds, false);
        main.postDelayed(countdown, 1000);
    }

    private void finish(VoiceCapture take, DictationEditor.Draft result, long first, float[] samples, String error) {
        finish(take, result, first, samples, error, null);
    }

    private void finish(VoiceCapture take, DictationEditor.Draft result, long first, float[] samples, String error,
            VoiceReviewAudio reviewAudio) {
        boolean posted = main.post(() -> {
            if (capture != take || take.cancel) {
                if (reviewAudio != null) reviewAudio.close();
                return;
            }
            boolean editorAvailable = panel != null && sameEditor();
            if (!editorAvailable && !keepsSession()) {
                if (reviewAudio != null) reviewAudio.close();
                close();
                return;
            }
            if (!editorAvailable) editorHidden();
            stopForegroundCapture();
            capture = null;
            reviewShortSound = take.shortCheck != null && take.shortCheck.needsPreview();
            draft = result;
            originalSpelling = take.originalSpelling;
            splitDraft = take.splitDraft;
            firstMs = first;
            finishAt = take.endedAt;
            responseMs = SystemClock.elapsedRealtime() - finishAt;
            if (result == null) {
                if (reviewAudio != null) reviewAudio.close();
                if (editorAvailable && canCheckGaps(samples)) retrySamples = samples;
                retrySource = take.rejection != null && take.rejection.canTryOtherSource() ? take.source.alternate() : null;
                show(State.RETRY, error);
                if (panel == null) postDraftNotice();
                return;
            }
            if (!reviewShortSound && take.source != VoiceOptions.microphoneSource(preferences)) {
                preferences.edit().putBoolean(VoiceOptions.COMPATIBLE_MICROPHONE,
                    take.source == VoiceCapture.Source.COMPATIBLE).apply();
            }
            state = State.REVIEW;
            main.removeCallbacks(countdown);
            ImeDiagnostics.voiceResult(diagnosticTake);
            if (!PrivacyControls.INSTANCE.getEnabled()) {
                recording = samples;
                if (samples != null && considerUsage && (VoiceOptions.energyReviewModel(service, language, result, samples.length) != null
                        || VoiceOptions.letterReviewModel(service, language, result, samples.length) != null
                        || ((VoiceOptions.absolutePlaceReviewModel(service, language, result, samples.length) != null
                                || VoiceOptions.groupedMultiplierReviewModel(service, language, result, samples.length) != null)
                            && VoiceOptions.numberReviewModel(service, modelDirectory, language) != null)
                        || (result.canReviewNumbers()
                            && VoiceEngine.supportsNumberReview(VoiceOptions.numberReviewLanguage(language), samples.length)
                            && VoiceOptions.numberReviewModel(service, modelDirectory, language) != null))) {
                    formulaReviewAudio = samples;
                }
                preferences.edit().putLong("last_response_ms", responseMs).putLong("last_first_ms", firstMs)
                    .remove("last_insert_ms").apply();
                if (considerUsage && !result.formulaSuggestion && !result.personalSuggestion) {
                    for (VoicePhraseHints.Change suggestion : result.suggestions()) {
                        VoiceTermHistory.suggestion(preferences, suggestion.label());
                    }
                }
            }
            if (reviewAudio != null) {
                if (formulaReviewAudio == null && mandarinReviewEnabled()
                        && !PrivacyControls.INSTANCE.getEnabled() && result.canReviewMandarinContext()) {
                    mandarinReviewAudio = reviewAudio;
                } else {
                    reviewAudio.close();
                }
            }
            if (!editorAvailable) {
                postDraftNotice();
            } else if (needsManualInsert) {
                previewOriginal(commitUnconfirmed);
            } else if (origin == null || origin.start() != origin.end()) {
                previewOriginal(true);
            } else if (!reviewShortSound && VoiceOptions.proseField(editorInfo.inputType)
                    && VoiceOptions.insertOnStop(preferences, shortUtterance)) {
                insertOriginal();
            } else {
                previewOriginal(false);
            }
            if (editorAvailable) {
                if (hasMandarinReviewAudio()) prepareMandarinReview();
                else prepareSpellingReview();
            }
        });
        if (!posted && reviewAudio != null) reviewAudio.close();
    }

    private void clearDraft() {
        if (sampleDraft) PracticeDraft.INSTANCE.setShown(service, false);
        sampleDraft = false;
        reviewShortSound = false;
        reviewCheck.cancel();
        dropSpellingPreparation();
        spellingReviewed = false;
        detachDraftPad(false);
        writeAttempt++;
        originalSpelling = null;
        main.removeCallbacks(countdown);
        if (capture != null) capture.requestCancel();
        stopForegroundCapture();
        clearDraftNotice();
        capture = null;
        keepWhenHidden = false;
        sourceTarget = null;
        pendingOrigin = null;
        pendingText = null;
        needsManualInsert = false;
        copyDraftOnly = false;
        commitUnconfirmed = false;
        retrySource = null;
        DictationDraftActivity.discard(draftEdit);
        draftEdit = null;
        editedText = null;
        practiceReview = false;
        splitDraft = false;
        retrySamples = null;
        draft = null;
        recording = null;
        formulaReviewAudio = null;
        if (mandarinReviewAudio != null) {
            mandarinReviewAudio.close();
            runtime.discardPreparedMandarin();
        }
        mandarinReviewAudio = null;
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

    private void stopForegroundCapture() {
        LongDictationService.stop(service, longSession);
        longSession = null;
    }

    private boolean sameEditor() {
        return editorConnection != null && editorInfo != null && service.getCurrentInputConnection() == editorConnection
            && service.getCurrentInputEditorInfo() == editorInfo && !privateEditor();
    }

    private boolean matches(DictationRange range) {
        return range != null && sameEditor() && !composing.getAsBoolean()
            && DictationConnection.matches(editorConnection, range);
    }

    // Never replace a selection. If the user has explicitly placed a single
    // caret instead, re-check it and offer Insert, without writing anything.
    public void cursorPlaced(int offset) {
        if (selectionPreview == null || !selectionPreview.isAttachedToWindow() || offset < 0
                || panel == null || draft == null || !copyDraftOnly || changing || commitUnconfirmed
                || written != null || !sameEditor() || !belongsToSource() || composing.getAsBoolean()) return;
        DictationRange here = DictationConnection.read(editorConnection, DictationRange.CONTEXT);
        if (here == null || here.start() != offset || here.end() != offset || here.afterReplacement(previewText()) == null) return;
        origin = here;
        needsManualInsert = true;
        previewOriginal(false);
    }

    private void insertOriginal() {
        if (changing || written != null || draft == null || commitUnconfirmed || copyDraftOnly || draftPad != null) return;
        if (!sameEditor() || !belongsToSource()) {
            editorHidden();
            return;
        }
        String text = previewText();
        if (!matches(origin) || origin.start() != origin.end() || origin.afterReplacement(text) == null) {
            DictationRange moved = composing.getAsBoolean() ? null
                : DictationConnection.read(editorConnection, DictationRange.CONTEXT);
            if (moved != null && moved.start() == moved.end() && moved.afterReplacement(text) != null) {
                origin = moved;
                needsManualInsert = true;
                if (panel != null) previewOriginal(false);
                else postDraftNotice();
            } else {
                origin = moved;
                requireDraftCopy();
            }
            return;
        }
        changing = true;
        int attempt = ++writeAttempt;
        pendingOrigin = origin;
        pendingText = text;
        boolean sent;
        try {
            sent = editorConnection.commitText(text, 1);
        } catch (RuntimeException unavailable) {
            sent = false;
        }
        if (attempt != writeAttempt || draft == null) return;
        if (!sent) {
            changing = false;
            commitUnconfirmed = true;
            requireDraftCopy();
            return;
        }
        verifyWrite(text, () -> {
            pendingOrigin = null;
            pendingText = null;
            if (sampleDraft) return;
            if (!PrivacyControls.INSTANCE.getEnabled()) {
                long inserted = SystemClock.elapsedRealtime() - finishAt;
                preferences.edit().putLong("last_insert_ms", inserted).apply();
                Log.i(VoiceRuntime.TAG, "Stop to result " + responseMs + " ms; stop to insert " + inserted + " ms");
            }
            ImeDiagnostics.commit(diagnosticTake, text.codePointCount(0, text.length()), "voice");
        }, () -> {
            commitUnconfirmed = true;
            requireDraftCopy();
        });
    }

    private boolean confirmOnReturn() {
        // Android editors may restartInput immediately inside commitText.
        // Confirm only if the complete text, cursor and both anchors match.
        if (!commitUnconfirmed || draft == null || pendingOrigin == null
                || pendingText == null || !pendingText.equals(previewText())) return false;
        DictationRange expected = pendingOrigin.afterReplacement(pendingText);
        if (!matches(expected)) return false;
        origin = pendingOrigin;
        written = pendingText;
        writtenRange = expected;
        pendingOrigin = null;
        pendingText = null;
        commitUnconfirmed = false;
        copyDraftOnly = false;
        needsManualInsert = false;
        clearDraftNotice();
        hidePanel();
        showActions();
        return true;
    }

    private void requireDraftCopy() {
        copyDraftOnly = true;
        if (panel != null) previewOriginal(true);
        else postDraftNotice();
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
        int attempt = ++writeAttempt;
        main.post(() -> readBack(attempt, utterance, expected, text, onVerified, onUnknown, 0));
    }

    private void readBack(int attempt, DictationEditor.Draft utterance, DictationRange expected, String text,
            Runnable onVerified, Runnable onUnknown, int retry) {
        if (attempt != writeAttempt || draft != utterance) return;
        if (!sameEditor()) {
            editorHidden();
            return;
        }
        if (matches(expected)) {
            changing = false;
            written = text;
            writtenRange = expected;
            onVerified.run();
            if (sampleDraft) { close(); return; }
            hidePanel();
            showActions();
        } else if (retry < 2) {
            // Fast editors return immediately. Some WebViews publish the change
            // several frames later. Retry only the read, never the write.
            main.postDelayed(() -> readBack(attempt, utterance, expected, text, onVerified, onUnknown, retry + 1),
                retry == 0 ? 90 : 390);
        } else {
            changing = false;
            writtenRange = null;
            onUnknown.run();
        }
    }

    private void showActions() {
        if (written == null || !sameEditor()) return;
        boolean canFormat = editedText == null && !formatted && (!written.equals(draft.formatted)
            || hasFormulaReviewAudio() || hasMandarinReviewAudio() || hasSpellingReview() || localSpelling() != null);
        String original = originalSpelling != null ? originalSpelling : draft.raw;
        boolean canRestore = !written.equals(original);
        int nextTerm = acceptedTerms.nextClearBit(0);
        boolean hasTerm = editedText == null && nextTerm < draft.suggestions().size()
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
                formatWithReview(this::formatWritten));
        }
        if (canRestore) {
            addAction(bar, style, canReplace ? t("换回原文", "Restore original") : t("原文", "Original"), () ->
                replaceWritten(original, () -> {
                    if (originalSpelling != null) {
                        originalSpelling = null;
                        draft = DictationEditor.draft(original, null, "", false);
                    }
                    editedText = null;
                    formatted = false;
                    acceptedTerms.clear();
                }));
        }
        if (hasTerm && !canFormat && !reviewFormula) {
            addAction(bar, style, draft.caseSuggestion() ? t("大小写建议", "Capitalization")
                : draft.spellingSuggestion ? t("拼写建议", "Spelling")
                : draft.mandarinSuggestion ? t("改字建议", "Wording suggestion")
                : t("改词建议", "Word suggestions"), () -> previewTerm(nextTerm));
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

    private boolean mandarinReviewEnabled() {
        return preferences.getBoolean(VoiceOptions.MANDARIN_CONTEXT_REVIEW, true);
    }

    private boolean hasMandarinReviewAudio() {
        return mandarinReviewAudio != null && mandarinReviewEnabled() && mandarinReviewAllowed(editorInfo);
    }

    private boolean prepareVoiceModels() {
        return preferences.getBoolean(VoiceOptions.PREPARE_IN_ADVANCE, true);
    }

    private void prepareMandarinReview() {
        if (!prepareVoiceModels() || !hasMandarinReviewAudio() || !sameEditor() || !modelMemoryAvailable()) return;
        File speech = Enhancements.speechDirectory(service);
        if (speech == null) return;
        VoiceReviewAudio audio = mandarinReviewAudio;
        // Only prepare weights here. The recording is read again after the user chooses Format.
        runtime.prepareMandarin(speech, () -> audio.isOpen() && prepareVoiceModels()
            && mandarinReviewEnabled() && !PrivacyControls.INSTANCE.getEnabled());
    }

    private void dropSpellingPreparation() {
        if (letterPreparation == null) return;
        letterPreparation = null;
        runtime.discardPreparedSpelling();
    }

    private void prepareSpellingReview() {
        if (!prepareVoiceModels() || !hasSpellingReview() || !sameEditor()
                || !OnDevicePerformance.isFast(service) || !modelMemoryAvailable()) return;
        File directory = Enhancements.mixedSpeechDirectory(service);
        if (directory == null) return;
        Object ticket = new Object();
        letterPreparation = ticket;
        // Only preload model weights. Reading the audio still requires tapping Format.
        runtime.prepareSpelling(directory, () -> letterPreparation == ticket && prepareVoiceModels()
            && !PrivacyControls.INSTANCE.getBlocksHistory()
            && preferences.getBoolean(VoiceOptions.JOIN_LETTERS, true));
    }

    private boolean spellingAllowed() {
        return VoiceEngine.X_ASR.equals(language) && mandarinReviewAllowed(editorInfo)
            && !PrivacyControls.INSTANCE.getBlocksHistory()
            && preferences.getBoolean(VoiceOptions.JOIN_LETTERS, true);
    }

    private boolean hasSpellingReview() {
        return !spellingReviewed && !reviewShortSound && originalSpelling != null && recording != null
            && editedText == null && draft != null && formulaReviewAudio == null && mandarinReviewAudio == null
            && spellingAllowed() && draft.canReviewSpelling(originalSpelling, recording.length);
    }

    // Review can involve loading a second recognizer. Keep the two exits available
    // immediately. A late inference must not edit a resumed or already formatted draft.
    private DraftCheck.Ticket startCheck(String heading, Runnable format) {
        DraftCheck.Ticket ticket = reviewCheck.begin();
        changing = true;
        panel.checking(heading, () -> {
            if (reviewCheck.finish(ticket)) endSkippedCheck(false);
        }, () -> {
            if (!reviewCheck.finish(ticket)) return;
            if (endSkippedCheck(true)) format.run();
        });
        return ticket;
    }

    private boolean endSkippedCheck(boolean continueFormatting) {
        changing = false;
        if (originalSpelling != null && continueFormatting) spellingReviewed = true;
        dropSpellingPreparation();
        if (draft == null) return false;
        if (!sameEditor()) {
            editorHidden();
            return false;
        }
        if (continueFormatting) return true;
        if (written == null) showPendingDraft();
        else {
            hidePanel();
            showActions();
        }
        return false;
    }

    // Suggestions about capitalization and spacing use the original letters only.
    // They need no recording. Never override other reviews,
    // edited text, user terms, private fields, or a disabled spelling option.
    private DictationEditor.Draft localSpelling() {
        if (spellingReviewed || reviewShortSound || editedText != null
                || draft == null || formulaReviewAudio != null || mandarinReviewAudio != null
                || PrivacyControls.INSTANCE.getBlocksHistory() || !mandarinReviewAllowed(editorInfo)
                || !preferences.getBoolean(VoiceOptions.JOIN_LETTERS, true)) return null;
        // A partial recognition such as "n tfs" may have been left untouched by
        // the joiner. It can still be offered on Format, never on direct insertion.
        DictationEditor.Draft result = draft.withLocalSpelling(originalSpelling != null ? originalSpelling : draft.raw);
        return result == draft ? null : result;
    }

    private void finishSpelling(Runnable format, DictationEditor.Draft checked) {
        if (!sameEditor()) { editorHidden(); return; }
        DictationEditor.Draft result = checked == draft ? localSpelling() : checked;
        spellingReviewed = true;
        if (result != null) draft = result;
        if (written != null && result != null) previewTerm(0);
        else format.run();
    }

    private void reviewSpelling(Runnable format) {
        if (!sameEditor()) return;
        File directory = Enhancements.mixedSpeechDirectory(service);
        if (directory == null || !modelMemoryAvailable() || !showPanel()) {
            dropSpellingPreparation();
            finishSpelling(format, draft);
            return;
        }
        DictationEditor.Draft utterance = draft;
        String original = originalSpelling;
        float[] samples = recording;
        DraftCheck.Ticket request = startCheck(t("正在核对拼写", "Checking spelling…"), format);
        runtime.reviewSpelling(directory, samples, () -> reviewCheck.current(request) && draft == utterance
            && !PrivacyControls.INSTANCE.getBlocksHistory() && preferences.getBoolean(VoiceOptions.JOIN_LETTERS, true),
            heard -> main.post(() -> {
                if (!reviewCheck.finish(request) || draft != utterance) return;
                letterPreparation = null;
                changing = false;
                if (!sameEditor()) { editorHidden(); return; }
                DictationEditor.Draft checked = spellingAllowed() && editedText == null && recording == samples
                    ? utterance.withSpellingReview(original, samples.length, heard) : utterance;
                finishSpelling(format, checked);
            }));
    }

    private void formatWithReview(Runnable format) {
        if (hasSpellingReview()) {
            reviewSpelling(format);
            return;
        }
        DictationEditor.Draft casing = localSpelling();
        if (casing != null) {
            finishSpelling(format, casing);
            return;
        }
        VoiceReviewAudio audio = mandarinReviewAudio;
        mandarinReviewAudio = null;
        if (audio == null) {
            formatWithFormulaReview(format);
            return;
        }
        File context = Enhancements.mandarinReviewDirectory(service);
        File speech = Enhancements.speechDirectory(service);
        if (!sameEditor() || !mandarinReviewAllowed(editorInfo) || !mandarinReviewEnabled() || !modelMemoryAvailable()
                || context == null || speech == null || !showPanel()) {
            audio.close();
            runtime.discardPreparedMandarin();
            if (sameEditor()) format.run();
            return;
        }
        DictationEditor.Draft utterance = draft;
        DraftCheck.Ticket request = startCheck(t("正在核对普通话语境", "Checking Mandarin context…"), format);
        runtime.reviewMandarin(speech, context, audio, () -> reviewCheck.current(request) && draft == utterance
            && !PrivacyControls.INSTANCE.getEnabled() && mandarinReviewEnabled(), proposal -> main.post(() -> {
            if (!reviewCheck.finish(request) || draft != utterance) return;
            changing = false;
            if (!sameEditor()) { editorHidden(); return; }
            if (mandarinReviewAllowed(editorInfo) && mandarinReviewEnabled()) draft = utterance.withMandarinContext(proposal);
            if (written != null && draft != utterance) previewTerm(0);
            else format.run();
        }));
    }

    private void formatWithFormulaReview(Runnable format) {
        float[] samples = formulaReviewAudio;
        formulaReviewAudio = null;
        if (!sameEditor()) return;
        if (samples == null || !personalEditor(editorInfo) || PrivacyControls.INSTANCE.getEnabled()) {
            format.run();
            return;
        }
        DictationEditor.Draft utterance = draft;
        File multiplier = VoiceOptions.groupedMultiplierReviewModel(service, language, utterance, samples.length);
        File alternate = multiplier != null ? multiplier
            : VoiceOptions.absolutePlaceReviewModel(service, language, utterance, samples.length);
        File numberModel = alternate == null ? null : VoiceOptions.numberReviewModel(service, modelDirectory, language);
        if (numberModel != null) {
            reviewIndependent(utterance, samples, numberModel, alternate, multiplier != null, format);
        } else {
            reviewFormula(samples, true, format);
        }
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
        DraftCheck.Ticket request = startCheck(alternateReview ? t("正在复听算式", "Checking the formula…")
            : t("正在复听数字", "Checking spoken numbers…"), format);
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
            () -> reviewCheck.current(request) && draft == utterance,
            heard -> review.apply(heard).reheardFormula(), heard -> main.post(() -> {
            if (!reviewCheck.finish(request) || draft != utterance) return;
            changing = false;
            if (!sameEditor()) {
                editorHidden();
                return;
            }
            boolean reviewAllowed = personalEditor(editorInfo) && !PrivacyControls.INSTANCE.getEnabled();
            if (reviewAllowed) draft = review.apply(heard);
            if (draft.reheardFormula()) previewTerm(0);
            else if (reviewAllowed && alternateReview && utterance.canReviewNumbers()) reviewFormula(samples, false, format);
            else format.run();
        }));
    }

    private void reviewIndependent(DictationEditor.Draft utterance, float[] samples,
            File numberModel, File alternate, boolean groupedMultiplier, Runnable format) {
        if (!showPanel()) {
            format.run();
            return;
        }
        DraftCheck.Ticket request = startCheck(t("正在复听算式", "Checking the formula…"), format);
        String reviewLanguage = VoiceOptions.numberReviewLanguage(language);
        BooleanSupplier active = () -> reviewCheck.current(request) && draft == utterance;
        BiConsumer<String, String> result = (spoken, independent) -> main.post(() -> {
            if (!reviewCheck.finish(request) || draft != utterance) return;
            changing = false;
            if (!sameEditor()) {
                editorHidden();
                return;
            }
            boolean reviewAllowed = personalEditor(editorInfo) && !PrivacyControls.INSTANCE.getEnabled();
            if (reviewAllowed) {
                draft = groupedMultiplier ? utterance.withGroupedMultiplierReview(spoken, independent)
                    : utterance.withAbsolutePlaceValueCrossCheck(spoken, independent);
            }
            if (draft.reheardFormula()) {
                previewTerm(0);
            } else if (draft != utterance) {
                if (written == null) showCopy(draft.formatted);
                else formatWritten();
            } else if (groupedMultiplier && reviewAllowed) {
                reviewFormula(samples, true, format);
            } else {
                format.run();
            }
        });
        if (groupedMultiplier) {
            runtime.reviewGroupedMultiplier(numberModel, reviewLanguage, alternate, samples,
                modelMemoryAvailable(), active, utterance::supportsOppositeGroupedOperator, result);
        } else {
            runtime.reviewIndependent(numberModel, reviewLanguage, alternate, VoiceEngine.PARAKEET, samples,
                modelMemoryAvailable(), active, result);
        }
    }

    private String manualNote() {
        return t("无法确认光标位置，复制后可手动粘贴。", "Couldn’t verify the cursor. Copy and paste the draft manually.");
    }

    private String previewText() { return editedText == null ? draft.direct : editedText; }

    private boolean canCheckGaps(float[] samples) {
        return samples != null && modelDirectory != null && editorInfo != null && sameEditor()
            && ImeDiagnostics.MAIN_PRACTICE.equals(editorInfo.privateImeOptions)
            && service.getPackageName().equals(editorInfo.packageName) && mandarinReviewAllowed(editorInfo)
            && DraftReviewTask.eligible(language, samples.length, VoiceEngine.RATE, practiceReview && !autoStop,
                editedText == null && written == null, PrivacyControls.INSTANCE.getBlocksHistory());
    }

    private void findFragment() {
        if (state != State.RETRY || !canCheckGaps(retrySamples) || draft != null) return;
        draft = DictationEditor.draft("", null, "", false);
        state = State.REVIEW;
        checkPracticeAudio();
        if (draftEdit == null) restoreRetry();
    }

    private void restoreRetry() {
        draft = null;
        editedText = null;
        state = State.RETRY;
        if (panel != null && sameEditor()) show(State.RETRY, stateProblem);
    }

    private void editPreview() {
        if (!sameEditor() || draft == null || written != null || changing || draftPad != null || !belongsToSource()) return;
        if (composing.getAsBoolean()) return;
        InlineDraftPad pad = new InlineDraftPad(UiLanguage.contextFor(service), previewText(),
            !copyDraftOnly && !commitUnconfirmed, service.getDictationTaps(), this::finishDraftPad,
            this::changeDraftCharacter);
        if (!service.showDictationEditor(pad)) return;
        draftPad = pad;
        removePanel();
    }

    private void changeDraftCharacter(Runnable change) {
        InlineDraftPad current = draftPad;
        if (current == null || draft == null || changing || !belongsToSource()) return;
        service.finishDictationEditor(current, () -> {
            if (current == draftPad && draft != null && !changing && belongsToSource()) change.run();
        });
    }

    public void returnToPreview() {
        finishDraftPad(false);
    }

    private void finishDraftPad(boolean insert) {
        InlineDraftPad pad = draftPad;
        if (pad == null || draft == null || changing) return;
        service.finishDictationEditor(pad, () -> {
            if (pad != draftPad || draft == null || changing) return;
            if (pad.text().isBlank() && insert) {
                pad.requireText();
                return;
            }
            detachDraftPad(true);
            if (!sameEditor() || !belongsToSource() || !showPanel()) {
                editorHidden();
                return;
            }
            showLanguage(language);
            if (insert && !copyDraftOnly && !commitUnconfirmed) insertOriginal();
            else previewOriginal(copyDraftOnly || commitUnconfirmed);
        });
    }

    private void detachDraftPad(boolean save) {
        InlineDraftPad pad = draftPad;
        if (pad == null) return;
        draftPad = null;
        if (save && draft != null) {
            String text = pad.text();
            if (!text.isBlank() && !text.equals(previewText())) {
                acceptedTerms.clear();
                editedText = text.equals(draft.direct) ? null : text;
            }
        }
        service.hideDictationEditor(pad);
    }

    // Only explicit audio recovery on the local practice page needs its
    // own activity. That activity cannot issue a commit to any editor.
    private void checkPracticeAudio() {
        if (!sameEditor() || draft == null || written != null || changing) return;
        if (draftEdit != null) {
            if (draftEdit.getOpened()) return;
            DictationDraftActivity.discard(draftEdit);
            draftEdit = null;
        }
        DictationEditor.Draft editing = draft;
        boolean emptyRecovery = editing.raw.isEmpty() && retrySamples != null;
        float[] audio = emptyRecovery ? retrySamples : recording;
        DraftReviewTask gaps = canCheckGaps(audio) && editedText == null
            ? new DraftReviewTask(modelDirectory, editing.direct, audio, splitDraft,
                () -> practiceReview && draft == editing && written == null && editedText == null)
            : null;
        try {
            // Use the same starting text as the inline pad. Punctuation cleanup is not a manual edit.
            draftEdit = DictationDraftActivity.open(service, editing.direct, previewText(),
                !emptyRecovery && canFormatDraft(), gaps, (action, text) -> {
                    draftEdit = null;
                    if (draft != editing) return;
                    if (emptyRecovery) {
                        if (text == null || text.isBlank()) {
                            restoreRetry();
                            return;
                        }
                        draft = DictationEditor.draft(text, null, "", false);
                        retrySamples = null;
                    }
                    if (text != null) {
                        acceptedTerms.clear();
                        editedText = text.equals(draft.direct) ? null : text;
                    }
                    if (action == DictationDraftActivity.Action.FORMAT && panel != null && sameEditor()) {
                        formatPreview();
                        return;
                    }
                    showPendingDraft();
                });
        } catch (RuntimeException unavailable) {
            Toast.makeText(service, t("暂时无法打开编辑器", "Could not open the draft editor"), Toast.LENGTH_SHORT).show();
        }
    }

    private void showPendingDraft() {
        if (panel != null && sameEditor()) previewOriginal(copyDraftOnly);
    }

    private void stagePreview(String text) {
        if (text.isBlank()) return;
        acceptedTerms.clear();
        editedText = text.equals(draft.direct) ? null : text;
        showPendingDraft();
    }

    private void formatPreview() {
        acceptedTerms.clear();
        Runnable finishFormat = () -> {
            if (!draft.formulaSuggestion && !draft.formatted.isBlank()) {
                // Backing out of a suggestion keeps only the deterministic formatting.
                editedText = draft.formatted.equals(draft.direct) ? null : draft.formatted;
            }
            int firstSuggestion = nextDraftSuggestion(0);
            if (firstSuggestion < 0) showPendingDraft();
            else previewTerm(firstSuggestion);
        };
        if (draft.formulaSuggestion) formatWithFormulaReview(finishFormat);
        else formatWithReview(finishFormat);
    }

    private int nextDraftSuggestion(int start) {
        if (draft.personalSuggestion) {
            int next = acceptedTerms.nextClearBit(start);
            return next < draft.suggestions().size() ? next : -1;
        }
        BitSet selection = new BitSet();
        int count = draft.suggestions().size();
        for (int index = start; index < count; index++) {
            selection.set(index);
            if (!draft.withAcceptedTerms(selection).equals(draft.formatted)) return index;
            selection.clear(index);
        }
        return -1;
    }

    private boolean canFormatDraft() {
        return !draft.formatted.equals(draft.direct) || !draft.suggestions().isEmpty()
            || hasFormulaReviewAudio() || hasMandarinReviewAudio() || hasSpellingReview() || localSpelling() != null;
    }

    private void previewOriginal(boolean copyOnly) {
        if (panel == null || draft == null || written != null || changing) return;
        if (needsManualInsert && !commitUnconfirmed && origin == null && sameEditor() && !composing.getAsBoolean()) {
            origin = DictationConnection.read(editorConnection, DictationRange.CONTEXT);
            copyOnly = origin == null || origin.start() != origin.end();
        }
        copyDraftOnly = copyOnly;
        String text = previewText();
        boolean fullToolbar = InputOptions.INSTANCE.fullToolbar(service);
        String alternate;
        Runnable onAlternate;
        if (editedText != null) {
            alternate = t("恢复原稿", "Restore original");
            onAlternate = () -> stagePreview(draft.direct);
        } else if (sampleDraft) {
            alternate = "";
            onAlternate = null;
        } else if (canFormatDraft()) {
            alternate = t("整理", "Format");
            onAlternate = this::formatPreview;
        } else {
            alternate = t("重说", "Retry");
            onAlternate = fullToolbar ? this::startCapture : null;
        }
        String note = "";
        boolean selected = copyOnly && !commitUnconfirmed && origin != null && origin.start() != origin.end();
        if (selected) {
            note = t("点一下想插入的位置，已选文字会保留。", "Tap where to insert. Selected text will be kept.");
        } else if (copyOnly) {
            note = manualNote();
        } else if (needsManualInsert) {
            note = t("确认光标位置后插入。", "Check the cursor position before inserting.");
        } else if (reviewShortSound && editedText == null) {
            note = t("没听清，请核对后再插入。", "Unclear audio. Check before inserting.");
        } else if (!shortUtterance) {
            note = t("点文字，直接在键盘里修改。", "Tap the text to edit here.");
        }
        if (commitUnconfirmed) note = t("请先查看输入框。如果没写进去，可复制稿件。", "Check the field first. Copy the draft if it is missing.");
        String title = editedText == null ? t("听写稿", "Draft") : t("听写稿 · 已编辑", "Edited draft");
        if (sampleDraft && !copyOnly && !needsManualInsert) {
            title = t("例稿 · 未录音", "Practice draft · Mic off");
            note = editedText == null ? t("点「编辑」，再点「他」换成「她」。",
                "Tap Edit, then tap 他 and choose 她.") :
                t("插入后只会出现在试打框里。", "Insert places the text in the practice box only.");
        }
        var preview = panel.review(title, text, note, fullToolbar && recording != null ? this::playRecording : null,
            t("编辑", "Edit"), this::editPreview,
            alternate, onAlternate,
            copyOnly ? t("复制稿件", "Copy draft") : t("插入", "Insert"),
            copyOnly ? () -> copy(text) : this::insertOriginal);
        selectionPreview = selected ? preview : null;
        preview.setOnClickListener(view -> editPreview());
        panel.watchDraftActions(service.getDictationTaps(), preview);
        if (canCheckGaps(recording) && editedText == null && originalSpelling == null) {
            preview.setOnLongClickListener(view -> { checkPracticeAudio(); return true; });
        }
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
        String title = draft.caseSuggestion() ? t("大小写建议", "Review capitalization")
            : draft.spellingSuggestion ? t("核对拼写", "Check spelling")
            : draft.numberSuggestion ? t("核对数字", "Review number")
            : draft.letterSuggestion ? t("核对算式", "Review formula")
            : draft.formulaSuggestion ? t("公式建议", "Formula suggestion")
            : draft.mandarinSuggestion ? t("改字建议", "Wording suggestion") : t("改词建议", "Word suggestion");
        if (draft.personalSuggestion && draft.suggestions().size() > 1) {
            title = String.format(java.util.Locale.ROOT, t("改词建议 %d/%d", "Word suggestion %d/%d"),
                index + 1, draft.suggestions().size());
        }
        if (formulaChoice) {
            title = String.format(java.util.Locale.ROOT, t("建议 %d/%d", "Suggestion %d/%d"),
                index + 1, draft.suggestions().size());
            change = t("看清建议稿后再采用。", "Check the preview before applying.");
        }
        if (written == null) {
            int following = nextDraftSuggestion(index + 1);
            int nextDraft = following >= 0 ? following : nextDraftSuggestion(0);
            panel.review(title, revised, change, null,
                t("返回稿件", "Back to draft"), this::showPendingDraft,
                t("下一条", "Next suggestion"), nextDraft < 0 || nextDraft == index ? null : () -> previewTerm(nextDraft),
                t("采用建议", "Use suggestion"), () -> {
                    if (!draft.personalSuggestion) {
                        stagePreview(revised);
                        return;
                    }
                    // Keep each confirmed change. Never apply the remaining suggestions in bulk.
                    acceptedTerms.set(index);
                    editedText = revised.equals(draft.direct) ? null : revised;
                    int remaining = nextDraftSuggestion(0);
                    if (remaining >= 0) previewTerm(remaining);
                    else showPendingDraft();
                });
            return;
        }
        String alternate = formulaChoice ? t("下一条建议", "Next suggestion")
            : draft.numberSuggestion ? t("保留原数字", "Keep original number")
            : draft.letterSuggestion || draft.mandarinSuggestion || draft.spellingSuggestion ? t("保留原稿", "Keep original")
            : t("下一条", "Next");
        Runnable onAlternate = draft.reheardFormula() && !formulaChoice ? () -> {
            if (canReplace) formatWritten();
            else showCopy(draft.formatted);
        } : draft.mandarinSuggestion || draft.spellingSuggestion ? () -> {
            hidePanel();
            showActions();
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
            draft.formulaSuggestion ? t("公式建议", "Formula suggestion") : t("改词建议", "Word suggestions"),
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
        if (written == null) close();
        else dismissPanel();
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
        stateProblem = problem;
        main.removeCallbacks(countdown);
        if (longSession != null) {
            switch (next) {
                case STARTING: longSession.show(LongDictationService.Status.STARTING); break;
                case RECORDING: longSession.show(LongDictationService.Status.LISTENING); break;
                case PAUSING: longSession.show(LongDictationService.Status.PAUSING); break;
                case PAUSED: longSession.show(LongDictationService.Status.PAUSED); break;
                case DECODING: longSession.show(LongDictationService.Status.DECODING); break;
            }
        }
        if (panel == null) return;
        switch (next) {
            case READY: panel.microphone(t("点麦克风开始", "Tap the microphone to start"), "", false, false, null); break;
            case STARTING: panel.microphone(t("正在打开麦克风…", "Starting the microphone…"), "", true, false, this::close); break;
            case RECORDING:
                if (shortUtterance) {
                    panel.microphone(t("正在听", "Listening"), releaseToStop
                        ? t("松开空格开始识别", "Release the spacebar to transcribe")
                        : autoStop ? t("说完停一下，或点停止", "Pause or tap Stop when finished")
                        : t("说完点停止", "Tap Stop when finished"), true, true, this::close);
                } else {
                    panel.longCapture(false, capture.elapsedSeconds(), captureLimitSeconds,
                        this::pauseCapture, this::recordOrStop, this::close);
                }
                updateCountdown();
                break;
            case PAUSING: panel.waiting(t("正在暂停…", "Pausing…"), "", this::close); break;
            case PAUSED:
                panel.longCapture(true, capture.elapsedSeconds(), captureLimitSeconds,
                    this::resumeCapture, this::recordOrStop, this::close);
                break;
            case DECODING: panel.waiting(t("在手机上识别", "Transcribing on your phone"), this::close); break;
            case RETRY:
                VoiceCapture.Source alternative = retrySource;
                if (alternative == null && canCheckGaps(retrySamples)) {
                    panel.review(t("未识别出文字", "No transcript"), problem,
                        t("可在本机分段复听，先核对再插入。", "Check for fragments on device before inserting."),
                        null, t("重说", "Retry"), this::startCapture, null, null,
                        t("找回片段", "Find fragments"), this::findFragment);
                } else if (alternative == null) {
                    panel.error(problem, t("重说", "Retry"), this::startCapture);
                } else {
                    String retry = alternative == VoiceCapture.Source.COMPATIBLE
                        ? t("试用兼容收音", "Try compatible mic") : t("试用标准收音", "Try standard mic");
                    panel.error(problem, retry, () -> startCapture(alternative));
                }
                break;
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
