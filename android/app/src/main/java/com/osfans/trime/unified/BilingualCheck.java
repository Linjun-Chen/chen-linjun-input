// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** QA only. Choose a complete recognition, never splice words or rewrite either draft. */
final class BilingualCheck {
    private static final Pattern UNIT = Pattern.compile("[a-z]+(?:['’][a-z]+)*|[\\u3400-\\u9fff]|[0-9]+");
    private BilingualCheck() {}

    private static final class Counts {
        int en, zh, total;
        final HashSet<String> unique = new HashSet<>();
        final HashMap<String,Integer> english = new HashMap<>();

        Counts(String text) {
            var items = UNIT.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
            while (items.find()) {
                String word = items.group();
                char c = word.charAt(0);
                total++;
                unique.add(word);
                if (c >= 'a' && c <= 'z') {
                    en++;
                    english.put(word, english.getOrDefault(word, 0) + 1);
                } else if (c >= '\u3400') zh++;
            }
        }
    }

    static boolean mixed(String text) {
        if (text == null || text.length() > 4096) return false;
        Counts counts = new Counts(text);
        return counts.en >= 2 && counts.zh >= 2;
    }

    static boolean preferSplit(String whole, String divided) {
        if (whole == null || divided == null || whole.length() > 4096 || divided.length() > 4096) return false;
        Counts b = new Counts(divided);
        if (b.en < 8 || b.zh < 6 || b.zh > 12 * b.en) return false;
        Counts a = new Counts(whole);
        if (b.total < a.total + 6 || b.en < a.en || b.zh < a.zh || b.unique.size() < a.unique.size()) return false;
        int shared = 0;
        for (var entry : a.english.entrySet()) {
            shared += Math.min(entry.getValue(), b.english.getOrDefault(entry.getKey(), 0));
        }
        // Require at least three English additions for every two losses, counting duplicates.
        return 2 * (b.en - shared) >= 3 * (a.en - shared);
    }

    static String alternative(String original, Supplier<String> split, BooleanSupplier blocked) {
        if (blocked.getAsBoolean()) return null;
        try {
            String candidate = split.get();
            if (blocked.getAsBoolean() || !preferSplit(original, candidate)) return null;
            return candidate;
        } catch (RuntimeException | LinkageError unavailable) {
            // The first recognition is already available. Never deliver a partial second take.
            return null;
        }
    }
}
