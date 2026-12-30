// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/** QA practice only. Snapshot the opt-in when the take starts. */
final class PracticeDecoding {
    static final String KEY = "qa_practice_first_pass_v1";
    static final int OFF = 0, ACOUSTIC = 1, SPEECH = 2, BILINGUAL = 3, PAUSES = 4;
    private PracticeDecoding() {}

    static int read(int value) {
        return value == ACOUSTIC || value == SPEECH || value == BILINGUAL || value == PAUSES ? value : OFF;
    }

    static int capture(String app, int saved, boolean manualPractice, boolean insertDirectly) {
        return manualPractice && !insertDirectly && "local.rime.unified.qa".equals(app) ? read(saved) : OFF;
    }

    static boolean split(int mode, IntSupplier acoustic, BooleanSupplier speech, BooleanSupplier blocked) {
        if (read(mode) == OFF || blocked.getAsBoolean()) return false;
        int route = acoustic.getAsInt();
        if ((route != DraftRoute.SPLIT && route != DraftRoute.GUARD_ONLY) || blocked.getAsBoolean()) return false;
        if (mode == ACOUSTIC) return route == DraftRoute.SPLIT;
        return speech.getAsBoolean() && !blocked.getAsBoolean();
    }
}
