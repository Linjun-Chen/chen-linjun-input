// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

/** Scores optional comparisons only. No microphone or editor access.
 * Staging is a single explicit action inside the confirmation editor.
 */
public final class DraftTrial {
    private DraftTrial() {}
    private static final double[] WEIGHTS = {
        -9.745591216462696, -0.5435352129318153, 1.7777273176755182, 0.8282415984663803, 1.777000003911152,
        9.3093564727195, -1.1406694865024851, 1.02454608287871, 1.5261606108106625, -3.3683688674687478,
        -3.4858998798941956, 0.99859218556311, 0.2275605339835365, 0.9355029697727671
    };
    public static boolean useful(String whole, String split) {
        if (!CompareRank.invite(whole, split)) return false;
        double[] f = CompareRank.features(whole, split);
        double logit = WEIGHTS[0];
        for (int i = 1; i < WEIGHTS.length; i++) logit += WEIGHTS[i] * f[i - 1];
        return logit >= Math.log(4.0); // probability >= 0.80
    }
    public static boolean caution(String raw, String split) {
        return AdditiveReview.sensitiveDifference(raw, split);
    }

    /** Return a candidate only for a current, unchanged, explicitly approved preview.
     * The consumer still must offer restore and a separate user action to insert.
     */
    public static String stage(AdditiveReview review, String original, String current,
                               boolean explicit, boolean keyFactsChecked, boolean live, boolean blocked) {
        if (review == null || !explicit || !live || blocked || original == null || !original.equals(current)
                || !original.equals(review.preview())) return null;
        String other = review.reference();
        if (other == null || !useful(original,other)
                || (caution(original,other) && !keyFactsChecked)) return null;
        if (!other.equals(review.reference()) || !original.equals(review.preview())) return null;
        review.close();
        return other;
    }
}
