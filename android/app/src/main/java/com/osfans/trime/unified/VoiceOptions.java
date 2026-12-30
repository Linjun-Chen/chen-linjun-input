// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import java.io.File;

public final class VoiceOptions {
    static final String MIXED_RECOVERY = "mixed_recovery";
    static final String PREPARE_IN_ADVANCE = "prepare_in_advance";
    static final String MANDARIN_CONTEXT_REVIEW = "mandarin_context_review";
    static final String CHECK_SHORT_SOUND = "check_short_sound";
    static final String JOIN_LETTERS = "join_spelled_letters";
    static final String COMPATIBLE_MICROPHONE = "compatible_microphone";
    private static final String SHORT_INSERT = "short_insert_on_stop";
    private static final String LONG_INSERT = "long_insert_on_stop";

    public enum SpaceAction { HOLD, PAUSE, OFF }

    private VoiceOptions() {}

    static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("unified_voice", Context.MODE_PRIVATE);
    }

    static VoiceCapture.Source microphoneSource(SharedPreferences preferences) {
        return preferences.getBoolean(COMPATIBLE_MICROPHONE, false)
            ? VoiceCapture.Source.COMPATIBLE : VoiceCapture.Source.RECOGNITION;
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

    static boolean insertOnStop(SharedPreferences preferences, boolean shortDictation) {
        if (shortDictation) {
            return preferences.getBoolean(SHORT_INSERT, preferences.getBoolean("insert_on_stop", true));
        }
        return preferences.getBoolean(LONG_INSERT, false);
    }

    static void setInsertOnStop(SharedPreferences preferences, boolean shortDictation, boolean direct) {
        preferences.edit().putBoolean(shortDictation ? SHORT_INSERT : LONG_INSERT, direct).apply();
    }

    static boolean proseField(int inputType) {
        if ((inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int variant = inputType & InputType.TYPE_MASK_VARIATION;
        return variant != InputType.TYPE_TEXT_VARIATION_URI
            && variant != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            && variant != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            && variant != InputType.TYPE_TEXT_VARIATION_PASSWORD
            && variant != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            && variant != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    static String language(Context context) {
        String value = preferences(context).getString("recognition_language", "auto");
        boolean precisionReady = Enhancements.precisionEnglishDirectory(context) != null;
        if (VoiceEngine.PARAKEET.equals(value) && precisionReady) return VoiceEngine.PARAKEET;
        boolean standardReady = Enhancements.speechDirectory(context) != null;
        if ((VoiceEngine.X_ASR.equals(value) || !standardReady)
                && Enhancements.mixedSpeechDirectory(context) != null) return VoiceEngine.X_ASR;
        if (!standardReady && precisionReady) return VoiceEngine.PARAKEET;
        if (VoiceEngine.PARAKEET.equals(value)) return "en";
        if ("zh".equals(value) || "en".equals(value)) return value;
        return "auto";
    }

    static File modelDirectory(Context context, String language) {
        if (VoiceEngine.X_ASR.equals(language)) return Enhancements.mixedSpeechDirectory(context);
        if (VoiceEngine.PARAKEET.equals(language)) return Enhancements.precisionEnglishDirectory(context);
        return Enhancements.speechDirectory(context);
    }

    static String recognizerName(String language) {
        if (VoiceEngine.X_ASR.equals(language)) return "X-ASR";
        if (VoiceEngine.PARAKEET.equals(language)) return "Parakeet v2";
        return "SenseVoice";
    }

    static String numberReviewLanguage(String language) {
        if (VoiceEngine.PARAKEET.equals(language)) return "en";
        return VoiceEngine.X_ASR.equals(language) ? "auto" : language;
    }

    static File numberReviewModel(Context context, File primaryModel, String language) {
        if (VoiceEngine.X_ASR.equals(language) || VoiceEngine.PARAKEET.equals(language)) {
            return Enhancements.speechDirectory(context);
        }
        return primaryModel;
    }

    static File letterReviewModel(Context context, String language, DictationEditor.Draft draft, int frames) {
        return !VoiceEngine.X_ASR.equals(language) && VoiceEngine.supportsLetterReview(frames)
            && draft.canReviewLetterScript() ? Enhancements.mixedSpeechDirectory(context) : null;
    }

    static File energyReviewModel(Context context, String language, DictationEditor.Draft draft, int frames) {
        return !VoiceEngine.PARAKEET.equals(language) && !"zh".equals(language) && VoiceEngine.supportsLetterReview(frames)
            && draft.canReviewEnergyUnit() ? Enhancements.precisionEnglishDirectory(context) : null;
    }

    static File absolutePlaceReviewModel(Context context, String language, DictationEditor.Draft draft, int frames) {
        return !VoiceEngine.PARAKEET.equals(language) && !"zh".equals(language) && VoiceEngine.supportsLetterReview(frames)
            && draft.canReviewAbsolutePlaceValue() ? Enhancements.precisionEnglishDirectory(context) : null;
    }

    static File groupedMultiplierReviewModel(Context context, String language, DictationEditor.Draft draft, int frames) {
        return VoiceEngine.X_ASR.equals(language) && VoiceEngine.supportsLetterReview(frames)
            && draft.canReviewGroupedMultiplier() ? Enhancements.numberReviewDirectory(context) : null;
    }
}
