// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/** Exercises the packaged editor without using a microphone or personal data. */
final class VoiceRegression {
    private VoiceRegression() {}

    static final class Sample {
        final int id;
        final String category;
        final String expected;
        final String result;
        final boolean audio;
        final double milliseconds;

        Sample(int id, String category, String expected, String result, boolean audio, double milliseconds) {
            this.id = id;
            this.category = category;
            this.expected = expected;
            this.result = result;
            this.audio = audio;
            this.milliseconds = milliseconds;
        }

        boolean passed() { return !audio && expected.equals(result); }
    }

    static List<Sample> run(Reader reader) throws IOException {
        BufferedReader lines = new BufferedReader(reader);
        List<Sample> samples = new ArrayList<>(30);
        String line;
        while ((line = lines.readLine()) != null) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\t", -1);
            if (parts.length < 4 || parts.length > 5) throw new IOException("Unexpected voice corpus format");
            int id = Integer.parseInt(parts[0]);
            if (id != samples.size() + 1) throw new IOException("Unexpected voice corpus order");
            String expected = parts[3].equals("<empty>") ? "" : parts[3].replace("\\n", "\n");
            if (parts[1].equals("audio")) {
                samples.add(new Sample(id, parts[1], expected, "", true, 0));
                continue;
            }
            String options = parts.length == 5 ? parts[4] : "";
            boolean numbers = options.equals("numeric");
            String rules = numbers ? "" : options;
            String raw = parts[2];
            long started = System.nanoTime();
            String actual = DictationEditor.draft(raw, VoicePhraseHints.suggest(raw, ""), rules, true,
                numbers, false).formatted;
            double milliseconds = (System.nanoTime() - started) / 1_000_000.0;
            samples.add(new Sample(id, parts[1], expected, actual, false, milliseconds));
        }
        if (samples.size() != 30) throw new IOException("Voice corpus must contain 30 cases");
        return samples;
    }
}
