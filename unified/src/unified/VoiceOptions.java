// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;

public final class VoiceOptions {
    static final String MIXED_RECOVERY = "mixed_recovery";
    static final String PREPARE_IN_ADVANCE = "prepare_in_advance";

    public enum SpaceAction { HOLD, PAUSE, OFF }

    private VoiceOptions() {}

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("unified_voice", Context.MODE_PRIVATE);
    }

    public static SpaceAction spaceAction(Context context) {
        String value = preferences(context).getString("space_action", "HOLD");
        if ("PAUSE".equals(value)) return SpaceAction.PAUSE;
        if ("OFF".equals(value)) return SpaceAction.OFF;
        return SpaceAction.HOLD;
    }

    static void setSpaceAction(Context context, SpaceAction action) {
        preferences(context).edit().putString("space_action", action.name()).apply();
    }

    public static int holdDelay(Context context) {
        int value = preferences(context).getInt("space_hold_ms", 450);
        return value == 320 || value == 650 ? value : 450;
    }

    static int shortSeconds(SharedPreferences preferences) {
        int value = preferences.getInt("short_seconds", 15);
        return value == 8 || value == 30 ? value : 15;
    }

    static int shortPause(SharedPreferences preferences) {
        return preferences.getInt("short_pause_ms", 900) == 1700 ? 1700 : 900;
    }

    static String language(Context context) {
        String value = preferences(context).getString("recognition_language", "auto");
        if ((VoiceEngine.X_ASR.equals(value) || Enhancements.speechDirectory(context) == null)
                && Enhancements.mixedSpeechDirectory(context) != null) return VoiceEngine.X_ASR;
        if ("zh".equals(value) || "en".equals(value)) return value;
        return "auto";
    }

    static File modelDirectory(Context context, String language) {
        return VoiceEngine.X_ASR.equals(language)
            ? Enhancements.mixedSpeechDirectory(context) : Enhancements.speechDirectory(context);
    }

    static String numberReviewLanguage(String language) {
        return VoiceEngine.X_ASR.equals(language) ? "auto" : language;
    }

    static File numberReviewModel(Context context, File primaryModel, String language) {
        return VoiceEngine.X_ASR.equals(language) ? Enhancements.speechDirectory(context) : primaryModel;
    }

    static File letterReviewModel(Context context, String language, DictationEditor.Draft draft, int frames) {
        return !VoiceEngine.X_ASR.equals(language) && VoiceEngine.supportsLetterReview(frames)
            && draft.canReviewLetterScript() ? Enhancements.mixedSpeechDirectory(context) : null;
    }
}
