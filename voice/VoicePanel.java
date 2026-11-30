// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import local.rime.ui.UiStyle;

final class VoicePanel extends FrameLayout {
    private final UiStyle style;
    private final LinearLayout controls;
    private final LinearLayout actions;
    private final FrameLayout body;
    private final TextView title;
    private final TextView language;
    private final TextView status;
    private final TextView note;
    private final ImageButton mic;
    private final ProgressBar level;

    VoicePanel(Context context, Runnable back, Runnable recordOrStop) {
        this(context, 0, back, recordOrStop);
    }

    VoicePanel(Context context, int keyboardHeight, Runnable back, Runnable recordOrStop) {
        super(context);
        style = new UiStyle(context);
        int screenDp = getResources().getConfiguration().screenHeightDp;
        int targetDp = keyboardHeight > style.dp(208)
            ? Math.round(keyboardHeight / getResources().getDisplayMetrics().density) : 300;
        int keyboardDp = screenDp <= 0 ? targetDp : Math.min(targetDp, Math.max(208, screenDp * 7 / 10));
        boolean compact = keyboardDp < 250;
        setBackgroundColor(style.page);

        LinearLayout stack = style.column();
        stack.setPadding(style.dp(12), style.dp(3), style.dp(12), style.dp(compact ? 18 : 36));
        addView(stack, new LayoutParams(-1, style.dp(keyboardDp), Gravity.BOTTOM));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton backButton = style.icon(R.drawable.arrow_back, t("返回键盘", "Return to keyboard"), style.control,
            style.ink, 13, back);
        header.addView(backButton, new LinearLayout.LayoutParams(style.dp(48), style.dp(48)));
        title = centered(t("离线语音", "Offline dictation"), 17, style.ink, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        language = centered(t("中英", "ZH/EN"), 13, style.muted, false);
        header.addView(language, new LinearLayout.LayoutParams(style.dp(48), -2));
        header.setMinimumHeight(style.dp(48));
        stack.addView(header, new LinearLayout.LayoutParams(-1, -2));

        body = new FrameLayout(context);
        body.setBackground(style.fill(style.surface, 16));
        LinearLayout.LayoutParams bodyLayout = new LinearLayout.LayoutParams(-1, 0, 1);
        bodyLayout.topMargin = style.dp(5);
        stack.addView(body, bodyLayout);

        controls = style.column();
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(style.dp(8), style.dp(3), style.dp(8), style.dp(3));
        status = centered("", 16, style.ink, true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        controls.addView(status, new LinearLayout.LayoutParams(-1, -2));
        mic = style.icon(R.drawable.mic, t("开始录音", "Start recording"), style.accent, style.onAccent, 28, recordOrStop);
        int diameter = style.dp(compact ? 48 : 62);
        LinearLayout.LayoutParams microphone = new LinearLayout.LayoutParams(diameter, diameter);
        microphone.setMargins(0, style.dp(6), 0, style.dp(3));
        controls.addView(mic, microphone);
        level = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        level.setProgressTintList(ColorStateList.valueOf(style.record));
        level.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        controls.addView(level, new LinearLayout.LayoutParams(style.dp(112), style.dp(6)));

        actions = new LinearLayout(context);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setMinimumHeight(style.dp(36));
        style.add(stack, actions, 7);
        note = centered("", 13, style.muted, false);
    }

    void microphone(String text, String hint, boolean active, boolean listening, Runnable cancel) {
        boolean visible = controls.getParent() == body;
        useBody(controls);
        title.setText(t("离线语音", "Offline dictation"));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setText(text);
        mic.setImageResource(active ? R.drawable.stop : R.drawable.mic);
        mic.setContentDescription(active ? t("结束录音", "Stop recording") : t("开始录音", "Start recording"));
        mic.setColorFilter(active ? style.onRecord : style.onAccent);
        mic.setBackground(style.ripple(active ? style.record : style.accent, 28));
        if (!visible || !listening) level.setProgress(0);
        level.setVisibility(listening ? VISIBLE : INVISIBLE);
        showNote(hint, cancel);
    }

    void secondsLeft(int seconds) {
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
        status.setText(t("正在听 · 剩余 " + seconds + " 秒", "Listening · " + seconds + " s left"));
    }

    void language(String label) { language.setText(label); }

    private String t(String chinese, String english) {
        return "zh".equals(getResources().getConfiguration().getLocales().get(0).getLanguage()) ? chinese : english;
    }

    void level(float value) {
        level.setProgress(Math.round(100 * (float) Math.sqrt(value)));
    }

    void waiting(String hint, Runnable cancel) {
        waiting(t("正在识别…", "Transcribing…"), hint, cancel);
    }

    void waiting(String heading, String hint, Runnable cancel) {
        LinearLayout content = style.column();
        content.setGravity(Gravity.CENTER);
        TextView text = centered(heading, 16, style.ink, true);
        text.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(text, new LinearLayout.LayoutParams(-1, -2));
        ProgressBar activity = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
        activity.setIndeterminate(true);
        activity.setIndeterminateTintList(ColorStateList.valueOf(style.accent));
        activity.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams indicator = new LinearLayout.LayoutParams(style.dp(96), style.dp(10));
        indicator.topMargin = style.dp(12);
        content.addView(activity, indicator);
        useBody(content);
        showNote(hint, cancel);
    }

    void error(String text, String action, Runnable onAction) {
        title.setText(t("离线语音", "Offline dictation"));
        TextView problem = centered(text, 16, style.ink, true);
        problem.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        useBody(problem);
        actions.removeAllViews();
        actions.setVisibility(onAction != null ? VISIBLE : GONE);
        if (onAction != null) actions.addView(style.button(action, true, onAction), actionWidth(1));
    }

    void review(String heading, String draft, String detail, Runnable play, String alternate,
            Runnable onAlternate, String action, Runnable onAction) {
        review(heading, draft, detail, play, alternate, onAlternate, null, null, action, onAction);
    }

    void review(String heading, String draft, String detail, Runnable play, String alternate,
            Runnable onAlternate, String extra, Runnable onExtra, String action, Runnable onAction) {
        title.setText(heading);
        LinearLayout content = style.column();
        content.setPadding(style.dp(10), style.dp(4), style.dp(10), style.dp(4));

        TextView result = style.label(draft, 18, style.ink, false);
        result.setLineSpacing(style.dp(3), 1.0f);
        result.setPadding(style.dp(5), style.dp(6), style.dp(5), style.dp(4));
        ScrollView transcript = new ScrollView(getContext());
        transcript.setFillViewport(true);
        transcript.addView(result);
        content.addView(transcript, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView changes = style.label(detail, 13, style.muted, false);
        style.add(content, changes, 1);
        useBody(content);

        actions.setVisibility(VISIBLE);
        actions.removeAllViews();
        if (play != null) addAction(t("试听", "Play"), false, 1, play, true);
        if (onAlternate != null) addAction(alternate, false, 2, onAlternate, onExtra != null || onAction != null);
        if (onExtra != null) addAction(extra, false, 2, onExtra, onAction != null);
        if (onAction != null) addAction(action, true, 3, onAction, false);
    }

    private void addAction(String label, boolean primary, int weight, Runnable run, boolean gap) {
        LinearLayout.LayoutParams layout = actionWidth(weight);
        if (gap) layout.rightMargin = style.dp(6);
        actions.addView(style.button(label, primary, run), layout);
    }

    private TextView centered(String text, int sp, int color, boolean medium) {
        TextView label = style.label(text, sp, color, medium);
        label.setGravity(Gravity.CENTER);
        return label;
    }

    private void useBody(View content) {
        if (content.getParent() == body) return;
        body.removeAllViews();
        body.addView(content, new LayoutParams(-1, -1));
    }

    private void showNote(String words, Runnable cancel) {
        actions.setVisibility(VISIBLE);
        actions.removeAllViews();
        actions.addView(note, actionWidth(3));
        note.setText(words);
        if (cancel != null) addAction(t("取消", "Cancel"), false, 1, cancel, false);
    }

    private LinearLayout.LayoutParams actionWidth(int weight) {
        return new LinearLayout.LayoutParams(0, -2, weight);
    }
}
