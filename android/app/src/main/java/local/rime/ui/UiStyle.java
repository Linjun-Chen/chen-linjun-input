// SPDX-License-Identifier: MIT
package local.rime.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.osfans.trime.unified.WindowAppearance;

public final class UiStyle {
    private final Context context;
    public final boolean dark;
    public final int page, surface, ink, muted, accent, onAccent, control, record, onRecord;

    public UiStyle(Context context) {
        this.context = context;
        dark = isDark(context);
        page = color(0xf0f3fa, 0x10131b);
        surface = color(0xffffff, 0x1a1f2b);
        ink = color(0x172035, 0xeff2ff);
        muted = color(0x53627a, 0xbac5db);
        accent = color(0x2456bb, 0xacc8ff);
        onAccent = color(0xffffff, 0x0d285b);
        control = color(0xeef2fb, 0x283244);
        record = color(0xa02842, 0xffa9b7);
        onRecord = color(0xffffff, 0x4a0f1d);
    }

    public static boolean applyActivityTheme(Activity activity) {
        boolean dark = isDark(activity);
        activity.setTheme(dark ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
        return dark;
    }

    public static boolean isDark(Context context) {
        boolean systemDark = (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
        return WindowAppearance.isDark(context, systemDark);
    }

    private int color(int light, int night) { return 0xff000000 | (dark ? night : light); }
    public int dp(int amount) { return Math.round(amount * context.getResources().getDisplayMetrics().density); }

    public GradientDrawable fill(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    public RippleDrawable ripple(int background, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(dark ? 0x26ffffff : 0x280b233f),
            fill(background, radius), fill(Color.WHITE, radius));
    }

    public LinearLayout column() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    public TextView label(String text, int size, int color, boolean medium) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(dp(2), 1.0f);
        if (medium) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    public Button button(String text, boolean primary, Runnable action) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setMinimumHeight(dp(48));
        button.setMinHeight(dp(48));
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(7), dp(12), dp(7));
        button.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
            new int[]{muted, primary ? onAccent : ink}));
        button.setStateListAnimator(null);
        int[][] states = {{-android.R.attr.state_enabled}, {}};
        GradientDrawable background = fill(control, 15);
        background.setColor(new ColorStateList(states, new int[]{control, primary ? accent : control}));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x26ffffff : 0x280b233f),
            background, fill(Color.WHITE, 15)));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    public ImageButton icon(int resource, String label, int background, int tint, int radius, Runnable action) {
        ImageButton view = new ImageButton(context);
        view.setImageResource(resource);
        view.setContentDescription(label);
        view.setColorFilter(tint);
        view.setBackground(ripple(background, radius));
        view.setScaleType(ImageButton.ScaleType.CENTER);
        view.setOnClickListener(button -> action.run());
        return view;
    }

    public LinearLayout activityPage(Activity activity) {
        return activityPage(activity, null);
    }

    public LinearLayout activityPage(Activity activity, LinearLayout fixedHeader) {
        return activityPage(activity, fixedHeader, null);
    }

    public LinearLayout activityPage(Activity activity, LinearLayout fixedHeader, LinearLayout fixedFooter) {
        LinearLayout viewport = column();
        viewport.setBackgroundColor(page);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        FrameLayout header = fixedHeader == null ? null : centerPage(activity, fixedHeader);
        if (fixedHeader != null) {
            fixedHeader.setPadding(dp(20), dp(12), dp(20), dp(8));
            viewport.addView(header, new LinearLayout.LayoutParams(-1, -2));
        }
        viewport.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        FrameLayout footer = fixedFooter == null ? null : centerPage(activity, fixedFooter);
        if (footer != null) {
            footer.setBackgroundColor(surface);
            viewport.addView(footer, new LinearLayout.LayoutParams(-1, -2));
        }
        if (Build.VERSION.SDK_INT >= 30) {
            activity.getWindow().setDecorFitsSystemWindows(false);
        }
        int layout = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        int appearance = dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        activity.getWindow().getDecorView().setSystemUiVisibility(layout | appearance);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
        activity.getWindow().setNavigationBarColor(Color.TRANSPARENT);
        viewport.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
                int imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
                view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, imeBottom));
                if (footer != null) footer.setVisibility(imeBottom > bars.bottom ? View.GONE : View.VISIBLE);
                if (header != null) {
                    boolean shortLandscape = activity.getResources().getConfiguration().orientation
                        == Configuration.ORIENTATION_LANDSCAPE && imeBottom > bars.bottom;
                    header.setVisibility(shortLandscape ? View.GONE : View.VISIBLE);
                }
            } else {
                if (footer != null) footer.setVisibility(insets.getSystemWindowInsetBottom() >
                    insets.getStableInsetBottom() + dp(80) ? View.GONE : View.VISIBLE);
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        scroll.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top == oldBottom - oldTop) return;
            View focused = scroll.findFocus();
            if (focused instanceof EditText) {
                focused.requestRectangleOnScreen(new Rect(0, 0, focused.getWidth(), focused.getHeight()), true);
            }
        });
        LinearLayout content = column();
        content.setPadding(dp(20), fixedHeader == null ? dp(18) : 0, dp(20), dp(30));
        scroll.addView(centerPage(activity, content));
        activity.setContentView(viewport);
        return content;
    }

    private FrameLayout centerPage(Activity activity, LinearLayout content) {
        FrameLayout centered = new FrameLayout(activity) {
            @Override protected void onMeasure(int width, int height) {
                FrameLayout.LayoutParams placement = (FrameLayout.LayoutParams) content.getLayoutParams();
                placement.width = Math.min(MeasureSpec.getSize(width), dp(580));
                super.onMeasure(width, height);
            }
        };
        centered.addView(content, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        return centered;
    }

    public void add(LinearLayout target, View child, int topDp) {
        LinearLayout.LayoutParams placement = new LinearLayout.LayoutParams(-1, -2);
        placement.topMargin = dp(topDp);
        target.addView(child, placement);
    }

    public LinearLayout card(LinearLayout parent, String title) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(fill(surface, 20));
        add(parent, card, 12);
        if (!title.isEmpty()) add(card, label(title, 19, ink, true), 0);
        return card;
    }
}
