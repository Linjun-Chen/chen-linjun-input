// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.util.function.BooleanSupplier;

/** Frozen before scoring the independent clips. Runs once after a manual stop in QA practice. */
final class DraftRoute {
    static final int ORIGINAL = 0;
    static final int GUARD_ONLY = 1;
    static final int SPLIT = 2;
    private static final double[] WEIGHTS = {
        5.58362051982389,
        -0.00568871540240885,
        0.7680153804833382,
        -4.928664355653856,
        0.0774305015968998,
        -3.7722246465090477,
        -0.058474649943933255,
        0.583132582799606,
        -21.89231014834021,
        -0.09347270102195211,
        4.568555408561481
    };

    private DraftRoute() {}

    static int decide(String application, String language, boolean manualPractice, boolean privateInput,
                      float[] pcm, int rate, BooleanSupplier cancelled) {
        if (!"local.rime.unified.qa".equals(application) || !manualPractice || privateInput
                || !"auto".equals(language) || cancelled.getAsBoolean()) return ORIGINAL;
        double[] x = DraftAcoustics.features(pcm, rate, cancelled);
        if (x == null || cancelled.getAsBoolean()) return ORIGINAL;
        return score(x);
    }

    static int score(double[] x) {
        if (x.length + 1 != WEIGHTS.length) return ORIGINAL;
        // Do not split low-coverage, long-silence or steady-background takes, even with a high logit.
        if (x[2] < .45 || x[5] > 7 || x[6] < 1) return ORIGINAL;
        double logit = WEIGHTS[0];
        for (int i = 0; i < x.length; i++) logit += WEIGHTS[i + 1] * x[i];
        if (!Double.isFinite(logit)) return ORIGINAL;
        return logit >= 0 ? SPLIT : GUARD_ONLY;
    }
}
