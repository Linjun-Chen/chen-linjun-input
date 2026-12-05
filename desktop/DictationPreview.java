// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.BitSet;

/** Applies the shared formatter without opening a microphone or editing another application. */
public final class DictationPreview {
    public static void main(String[] args) throws IOException {
        String raw = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        boolean reviewedNumber = args.length == 1 && args[0].equals("--review-number");
        String spoken = "";
        if (reviewedNumber) {
            int separator = raw.indexOf('\0');
            if (separator < 0) throw new IOException("Expected original and alternate transcripts");
            spoken = raw.substring(separator + 1);
            raw = raw.substring(0, separator);
        }
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        if (reviewedNumber) draft = draft.withNumberReview(spoken);
        if (reviewedNumber || args.length == 1 && args[0].equals("--review")) {
            Base64.Encoder encoder = Base64.getEncoder();
            System.out.println(encoder.encodeToString(draft.formatted.getBytes(StandardCharsets.UTF_8)));
            String suggested = "";
            if (draft.formulaSuggestion) {
                BitSet accepted = new BitSet();
                accepted.set(0);
                suggested = draft.withAcceptedTerms(accepted);
            }
            System.out.println(encoder.encodeToString(suggested.getBytes(StandardCharsets.UTF_8)));
            System.out.println(draft.canReviewNumbers());
            System.out.println(draft.canReviewMultiplier());
        } else {
            System.out.write(draft.formatted.getBytes(StandardCharsets.UTF_8));
        }
    }
}
