// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compare two readings of the same audio only after Format. An alternative is
 * a suggestion, never the direct transcript. Keep every character around it.
 */
final class SpellingReview {
    private SpellingReview() {}

    private static final Pattern RUN = Pattern.compile(
        "(?<![A-Za-z0-9_])[A-Za-z](?:[\\p{Zs}\\t]+[A-Za-z]){3,15}(?![A-Za-z0-9_])");
    private static final Pattern SINGLE = Pattern.compile(
        "(?:^|[\\p{Zs}\\t])([A-Za-z])(?:[\\p{Zs}\\t]|$)");

    private static final class Span {
        final String prefix, suffix, word;
        Span(String prefix, String suffix, String word) {
            this.prefix = prefix;
            this.suffix = suffix;
            this.word = word;
        }
    }

    // A single unambiguous run. Check the original decoder output and the
    // spelling used by the regular joiner, including all privacy exclusions.
    private static Span parse(String raw, String joined) {
        if (raw == null || joined == null || raw.length() > 192 || raw.equals(joined)
                || !SpokenLetters.mayReview(raw)) return null;
        Matcher run = RUN.matcher(raw);
        if (!run.find()) return null;
        String prefix = raw.substring(0, run.start()), suffix = raw.substring(run.end());
        String letters = run.group().replaceAll("[\\p{Zs}\\t]", "");
        if (run.find() || SINGLE.matcher(suffix).lookingAt()
                || !joined.startsWith(prefix) || !joined.endsWith(suffix)
                || joined.length() != prefix.length() + letters.length() + suffix.length()) return null;
        String word = joined.substring(prefix.length(), joined.length() - suffix.length());
        if (!word.matches("[A-Za-z]{4,16}") || !word.equalsIgnoreCase(letters)) return null;
        return new Span(prefix, suffix, word);
    }

    // This option is independent of the audio length. An unmodified single
    // run and the original spaces are required, even when no model is loaded.
    static VoicePhraseHints.Change casing(String raw, String joined) {
        Span before = parse(raw, joined);
        if (before == null) return null;
        String letters = raw.substring(before.prefix.length(), raw.length() - before.suffix.length());
        if (!letters.equals(letters.toUpperCase(Locale.ROOT))
                || VoiceFixes.protectedAt(raw, before.prefix.length(), raw.length() - before.suffix.length())) return null;
        String value = SpellingCase.suggest(before.word, before.prefix + " " + before.suffix);
        if (value == null || !value.equalsIgnoreCase(before.word) || value.equals(before.word)) return null;
        int start = before.prefix.length();
        return new VoicePhraseHints.Change(start, start + before.word.length(), before.word, value);
    }

    static boolean eligible(String raw, String joined, int frames) {
        if (!VoiceEngine.supportsLetterReview(frames)) return false;
        Span before = parse(raw, joined);
        // compare() cannot replace a name the dictionary already recognizes unless
        // the speaker explicitly requested spelling. Avoid loading a second model
        // for those cases. Do not guess an alternative from the dictionary.
        return before != null && (SpokenLetters.explicitReview(before.prefix)
            || !SpokenLetters.knownReviewName(before.word.toLowerCase(Locale.ROOT)));
    }

    static VoicePhraseHints.Change compare(String raw, String joined, String alternate) {
        Span before = parse(raw, joined);
        if (before == null || alternate == null || alternate.length() > 192) return null;
        Span after = parse(alternate, SpokenLetters.join(alternate));
        if (after == null || !before.prefix.equals(after.prefix) || !before.suffix.equals(after.suffix)) return null;
        String a = before.word.toLowerCase(Locale.ROOT);
        String b = after.word.toLowerCase(Locale.ROOT);
        if (!oneEdit(a, b)) return null;
        // No phonetic guesses or autocorrect. Only show the exact second
        // transcription if the user indicated spelling, or a dictionary
        // independently recognizes the corrected name but not the first.
        if (!SpokenLetters.explicitReview(before.prefix)
                && (SpokenLetters.knownReviewName(a) || !SpokenLetters.knownReviewName(b))) return null;
        int start = before.prefix.length();
        return new VoicePhraseHints.Change(start, start + before.word.length(), before.word, after.word);
    }

    private static boolean oneEdit(String a, String b) {
        if (a.length() > b.length()) return oneEdit(b, a);
        if (b.length() - a.length() > 1) return false;
        int different = 0;
        while (different < a.length() && a.charAt(different) == b.charAt(different)) different++;
        if (different == a.length()) return b.length() > a.length();
        int next = different + (a.length() == b.length() ? 1 : 0);
        return a.regionMatches(next, b, different + 1, a.length() - next);
    }
}
