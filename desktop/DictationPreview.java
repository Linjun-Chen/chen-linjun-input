// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.BitSet;
import java.util.StringJoiner;

/** Applies the shared formatter without opening a microphone or editing another application. */
public final class DictationPreview {
    public static void main(String[] args) throws IOException {
        String raw = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        String operation = args.length == 0 ? "" : args[0];
        boolean reviewedNumber = operation.equals("--review-number");
        boolean reviewedLetter = operation.equals("--review-letter");
        boolean reviewedEnergy = operation.equals("--review-energy");
        boolean energyAvailable = operation.equals("--can-review-energy");
        boolean reviewedMandarin = operation.equals("--review-mandarin");
        boolean applyMandarin = operation.equals("--apply-mandarin");
        boolean mandarinAvailable = operation.equals("--can-review-mandarin");
        boolean review = operation.equals("--review");
        boolean applyTerms = operation.equals("--apply-terms");
        String spoken = "";
        if (reviewedNumber || reviewedLetter || reviewedEnergy || reviewedMandarin || applyMandarin) {
            int separator = raw.indexOf('\0');
            if (separator < 0) throw new IOException("Expected original and alternate transcripts");
            spoken = raw.substring(separator + 1);
            raw = raw.substring(0, separator);
        }
        VoicePhraseHints.Suggestion hint = review || applyTerms || reviewedEnergy || energyAvailable
            || reviewedMandarin || applyMandarin || mandarinAvailable
            ? VoicePhraseHints.suggest(raw, "") : null;
        DictationEditor.Draft draft = DictationEditor.draft(raw, hint, "", true);
        if (energyAvailable) {
            System.out.println(draft.canReviewEnergyUnit());
            return;
        }
        if (mandarinAvailable) {
            System.out.println(draft.canReviewMandarin());
            return;
        }
        if (reviewedNumber) draft = draft.withNumberReview(spoken);
        if (reviewedLetter) draft = draft.withLetterScriptReview(spoken);
        if (reviewedEnergy) draft = draft.withEnergyUnitReview(spoken);
        if (reviewedMandarin || applyMandarin) draft = draft.withMandarinReview(spoken);
        if (reviewedNumber || reviewedLetter || reviewedEnergy || reviewedMandarin || review) {
            Base64.Encoder encoder = Base64.getEncoder();
            System.out.println(encoder.encodeToString(draft.formatted.getBytes(StandardCharsets.UTF_8)));
            StringJoiner formulas = new StringJoiner(",");
            if (draft.formulaSuggestion) {
                BitSet accepted = new BitSet();
                for (int index = 0; index < draft.suggestions().size(); index++) {
                    accepted.set(index);
                    formulas.add(encoder.encodeToString(draft.withAcceptedTerms(accepted).getBytes(StandardCharsets.UTF_8)));
                    accepted.clear(index);
                }
            }
            System.out.println(formulas);
            System.out.println(draft.canReviewNumbers());
            System.out.println(draft.canReviewMultiplier());
            System.out.println(draft.canReviewLetterScript());
            if (review && !draft.formulaSuggestion || reviewedMandarin && draft.mandarinSuggestion) {
                writeTermSuggestions(draft, encoder);
            }
        } else if (applyTerms || applyMandarin) {
            BitSet accepted = new BitSet();
            for (int index = 1; index < args.length; index++) {
                int choice = Integer.parseInt(args[index]);
                if (draft.formulaSuggestion || applyMandarin && !draft.mandarinSuggestion
                        || choice < 0 || choice >= draft.suggestions().size()) {
                    throw new IOException("Unknown term suggestion");
                }
                accepted.set(choice);
            }
            System.out.write(draft.withAcceptedTerms(accepted).getBytes(StandardCharsets.UTF_8));
        } else {
            System.out.write(draft.formatted.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void writeTermSuggestions(DictationEditor.Draft draft, Base64.Encoder encoder) {
        BitSet selection = new BitSet();
        for (int index = 0; index < draft.suggestions().size(); index++) {
            selection.set(index);
            if (!draft.withAcceptedTerms(selection).equals(draft.formatted)) {
                String label = draft.suggestions().get(index).label();
                System.out.println(index + "\t" + encoder.encodeToString(label.getBytes(StandardCharsets.UTF_8)));
            }
            selection.clear(index);
        }
    }
}
