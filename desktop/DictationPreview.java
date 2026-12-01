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
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        if (args.length == 1 && args[0].equals("--review")) {
            Base64.Encoder encoder = Base64.getEncoder();
            System.out.println(encoder.encodeToString(draft.formatted.getBytes(StandardCharsets.UTF_8)));
            if (draft.formulaSuggestion) {
                BitSet accepted = new BitSet();
                accepted.set(0);
                System.out.println(encoder.encodeToString(draft.withAcceptedTerms(accepted).getBytes(StandardCharsets.UTF_8)));
            }
        } else {
            System.out.write(draft.formatted.getBytes(StandardCharsets.UTF_8));
        }
    }
}
