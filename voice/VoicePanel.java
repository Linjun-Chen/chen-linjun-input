// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Button;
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
        ImageButton backButton = style.icon(R.drawable.arrow_back, "返回键盘", style.control,
            style.ink, 13, back);
        header.addView(backButton, new LinearLayout.LayoutParams(style.dp(48), style.dp(48)));
        title = centered("离线语音", 17, style.ink, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView language = centered("中英", 13, style.muted, false);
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
        mic = style.icon(R.drawable.mic, "开始录音", style.accent, style.onAccent, 28, recordOrStop);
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

    void microphone(String text, String hint, boolean active, boolean listening) {
        boolean visible = controls.getParent() == body;
        useBody(controls);
        title.setText("离线语音");
        status.setText(text);
        mic.setImageResource(active ? R.drawable.stop : R.drawable.mic);
        mic.setContentDescription(active ? "结束录音" : "开始录音");
        mic.setColorFilter(active ? style.onRecord : style.onAccent);
        mic.setBackground(style.ripple(active ? style.record : style.accent, 28));
        if (!visible || !listening) level.setProgress(0);
        level.setVisibility(listening ? VISIBLE : INVISIBLE);
        showNote(hint);
    }

    void level(float value) {
        level.setProgress(Math.round(100 * (float) Math.sqrt(value)));
    }

    void waiting(String hint) {
        LinearLayout content = style.column();
        content.setGravity(Gravity.CENTER);
        TextView text = centered("正在识别…", 16, style.ink, true);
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
        showNote(hint);
    }

    void error(String text, String action, Runnable onAction) {
        title.setText("离线语音");
        TextView problem = centered(text, 16, style.ink, true);
        problem.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        useBody(problem);
        actions.removeAllViews();
        actions.setVisibility(onAction != null ? VISIBLE : GONE);
        if (onAction != null) actions.addView(style.button(action, true, onAction), actionWidth(1));
    }

    void review(String draft, VoicePhraseHints.Suggestion suggestion, boolean usingSuggestion, String error,
            Runnable toggleSuggestion, Runnable retry, Runnable insert) {
        String example = suggestion == null ? "" : suggestion.example;
        if (suggestion != null && suggestion.edits > 1) example += " 等 " + suggestion.edits + " 处";
        String label = suggestion == null ? null : usingSuggestion ? "查看原识别" : "采用建议";
        review("识别结果", draft, error, example, label, toggleSuggestion, null, null, retry, insert);
    }

    void review(String heading, String draft, String error, String example, String comparisonLabel,
            Runnable comparison, String suggestionLabel, Runnable suggestion, Runnable retry, Runnable insert) {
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
        if (comparisonLabel != null || suggestionLabel != null) {
            LinearLayout options = new LinearLayout(getContext());
            options.setGravity(Gravity.CENTER_VERTICAL);
            if (!example.isEmpty() && error.isEmpty()) {
                TextView changes = style.label(example, 13, style.muted, false);
                changes.setMaxLines(2);
                changes.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams detail = new LinearLayout.LayoutParams(0, -2, 1);
                detail.rightMargin = style.dp(6);
                options.addView(changes, detail);
            }
            if (comparisonLabel != null) addReviewButton(options, comparisonLabel, comparison, suggestionLabel != null);
            if (suggestionLabel != null) addReviewButton(options, suggestionLabel, suggestion, false);
            style.add(content, options, 1);
        }
        if (!error.isEmpty()) content.addView(centered(error, 13, style.record, false));
        useBody(content);

        actions.setVisibility(VISIBLE);
        actions.removeAllViews();
        LinearLayout.LayoutParams secondary = actionWidth(1);
        secondary.rightMargin = style.dp(8);
        actions.addView(style.button("重说", false, retry), secondary);
        actions.addView(style.button("插入并返回", true, insert), actionWidth(2));
    }

    private void addReviewButton(LinearLayout parent, String label, Runnable action, boolean spaced) {
        Button option = style.button(label, false, action);
        option.setTextSize(13);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-2, style.dp(48));
        if (spaced) layout.rightMargin = style.dp(6);
        parent.addView(option, layout);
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

    private void showNote(String words) {
        actions.setVisibility(VISIBLE);
        if (note.getParent() != actions) {
            actions.removeAllViews();
            actions.addView(note, new LinearLayout.LayoutParams(-1, -2));
        }
        note.setText(words);
    }

    private LinearLayout.LayoutParams actionWidth(int weight) {
        return new LinearLayout.LayoutParams(0, -2, weight);
    }
}
