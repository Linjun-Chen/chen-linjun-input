// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

/** Rank public expansions only. Never build the Rime menu twice or read the text field. */
final class InitialsChoice {
    // The first four paths carry most of the evidence. Keep the graph small on long inputs.
    private static final int LIMIT = 4;
    static final int VOID = 0x00ffffff;

    static int event(int slot) {
        if (slot < 1 || slot > LIMIT) throw new IllegalArgumentException("Invalid initials index");
        return (1 << 30) | (slot << 4);
    }
    final String[] words = new String[LIMIT];
    final int[] indices = new int[LIMIT];
    final float[] penalty = new float[LIMIT];
    int count;
    private InitialsChoice() {}

    static boolean valid(String schema, String raw) {
        return MandarinChoices.FULL.equals(schema) && InitialsBeam.fits(raw);
    }

    // Selection, protected shortcuts, competing complete Chinese words, and duplicates are
    // checked by the final Rime filter. Only an ordinal crosses that boundary.
    static InitialsChoice propose(InitialsBeam decoder, String raw) {
        if (decoder == null || !InitialsBeam.fits(raw)) return null;
        InitialsBeam.Path[] paths = decoder.decode(raw);
        InitialsChoice out = new InitialsChoice();
        for (int i = 0; i < Math.min(LIMIT, paths.length); ++i) {
            InitialsBeam.Path p = paths[i];
            if (!p.supported(raw.length())) continue;
            out.words[out.count] = p.phrase();
            out.penalty[out.count] = (paths[0].score - p.score) / (80f * (raw.length() + 1));
            out.indices[out.count++] = i + 1;
        }
        return out.count == 0 ? null : out;
    }

    int choose(float[] scores) {
        if (count == 0 || scores == null || scores.length != count) return 0;
        // Longer runs of initials are ambiguous. Require both a strong phrase and
        // a clear lead over other supported expansions. Never relax the short path.
        boolean longer = words[0].length() > 10;
        float top = Float.NEGATIVE_INFINITY, next = Float.NEGATIVE_INFINITY;
        int best = 0;
        for (int i = 0; i < count; i++) {
            if (!Float.isFinite(scores[i])) return 0;
            float adjusted = scores[i] - penalty[i];
            if (adjusted > top) {
                next = top;
                top = adjusted;
                best = indices[i];
            } else if (adjusted > next) {
                next = adjusted;
            }
        }
        if (top <= (longer ? -3.6f : -4.05f)) return 0;
        if (longer && top - next < 0.25f) return 0;
        return best;
    }
}
