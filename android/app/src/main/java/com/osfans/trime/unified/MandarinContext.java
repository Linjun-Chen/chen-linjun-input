// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.LongBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Proposes one same-pinyin change supported by a second transcript and the masked sentence. */
final class MandarinContext {
    private static final int MAX_MODEL_CHARACTERS = 256;
    private static final int VOCABULARY = 21_128;
    private static final int TERM_LENGTH = 6;
    private static final int TERM_BYTES = Character.BYTES * TERM_LENGTH;
    private static final double MINIMUM_LOG_ODDS = Math.log(20);
    private static final String PUNCTUATION = "，。！？；：、…—「」『』“”‘’《》（）,.!?:;'\"()-";

    private MandarinContext() {}

    static boolean isMandarin(String text) {
        int characters = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (han(c)) characters++;
            else if (!space(c) && PUNCTUATION.indexOf(c) < 0) return false;
        }
        return characters >= 5;
    }

    static boolean canScore(String text) {
        return text.length() <= MAX_MODEL_CHARACTERS && isMandarin(text);
    }

    private static boolean han(char value) {
        return (value >= '\u3400' && value <= '\u4dbf') || (value >= '\u4e00' && value <= '\u9fff');
    }

    private static boolean space(char value) {
        return Character.isWhitespace(value) || Character.isSpaceChar(value);
    }

    static final class Lexicon {
        private final Map<Character, List<String>> readings = new HashMap<>();
        private final ByteBuffer terms;

        Lexicon(File directory) throws IOException {
            try (var lines = Files.newBufferedReader(new File(directory, "readings.tsv").toPath(), StandardCharsets.UTF_8)) {
                for (String line; (line = lines.readLine()) != null;) {
                    if (line.length() < 3 || line.charAt(1) != '\t') throw new IOException("Invalid pronunciation row");
                    readings.put(line.charAt(0), List.of(line.substring(2).split(" ")));
                }
            }
            terms = ByteBuffer.wrap(Files.readAllBytes(new File(directory, "terms.bin").toPath()));
            if (terms.capacity() == 0 || terms.capacity() % TERM_BYTES != 0) throw new IOException("Invalid terms index");
        }

        boolean homophone(char before, char after) {
            var first = readings.get(before);
            var second = readings.get(after);
            return first != null && second != null && first.stream().anyMatch(second::contains);
        }

        int longestTerm(String text, int offset) {
            for (int length = TERM_LENGTH; length >= 2; length--) {
                int first = Math.max(0, offset - length + 1);
                int last = Math.min(offset, text.length() - length);
                for (int start = first; start <= last; start++) {
                    if (contains(text, start, length)) return length;
                }
            }
            return 0;
        }

        private boolean contains(String text, int start, int length) {
            int low = 0;
            int high = terms.capacity() / TERM_BYTES - 1;
            while (low <= high) {
                int row = (low + high) >>> 1;
                int order = 0;
                for (int i = 0; i < TERM_LENGTH && order == 0; i++) {
                    char c = i < length ? text.charAt(start + i) : 0;
                    order = terms.getChar(row * TERM_BYTES + i * Character.BYTES) - c;
                }
                if (order == 0) return true;
                if (order < 0) low = row + 1;
                else high = row - 1;
            }
            return false;
        }

        boolean protects(String text, VoicePhraseHints.Change change) {
            int before = longestTerm(text, change.start);
            if (before < 3) return false;
            String revised = text.substring(0, change.start) + change.spelling + text.substring(change.end);
            return before > longestTerm(revised, change.start);
        }
    }

    static List<VoicePhraseHints.Change> candidates(String draft, String heard, Lexicon lexicon) {
        if (!canScore(draft) || heard.isEmpty() || heard.length() > MAX_MODEL_CHARACTERS || draft.equals(heard)) {
            return List.of();
        }
        StringBuilder source = new StringBuilder(draft.length());
        int[] offsets = new int[draft.length()];
        for (int i = 0; i < draft.length(); i++) {
            if (!han(draft.charAt(i))) continue;
            offsets[source.length()] = i;
            source.append(draft.charAt(i));
        }
        StringBuilder alternate = new StringBuilder(heard.length());
        for (int i = 0; i < heard.length(); i++) if (han(heard.charAt(i))) alternate.append(heard.charAt(i));
        if (source.toString().contentEquals(alternate)) return List.of();
        List<int[]> matches = new ArrayList<>();
        match(source, 0, source.length(), alternate, 0, alternate.length(), matches);
        List<VoicePhraseHints.Change> candidates = new ArrayList<>();
        int left = 0, right = 0;
        for (int[] block : matches) {
            if (block[0] - left == 1 && block[1] - right == 1
                    && hasAnchors(source, left, alternate, right)
                    && lexicon.homophone(source.charAt(left), alternate.charAt(right))) {
                int offset = offsets[left];
                candidates.add(new VoicePhraseHints.Change(offset, offset + 1,
                    String.valueOf(source.charAt(left)), String.valueOf(alternate.charAt(right))));
            }
            left = block[0] + block[2];
            right = block[1] + block[2];
        }
        return candidates;
    }

    private static boolean hasAnchors(CharSequence source, int left, CharSequence alternate, int right) {
        if (left < 2 || right < 2 || left + 2 >= source.length() || right + 2 >= alternate.length()) return false;
        return source.charAt(left - 2) == alternate.charAt(right - 2)
            && source.charAt(left - 1) == alternate.charAt(right - 1)
            && source.charAt(left + 1) == alternate.charAt(right + 1)
            && source.charAt(left + 2) == alternate.charAt(right + 2);
    }

    // Match the longest contiguous block first. Use the earliest occurrence on ties.
    private static void match(CharSequence source, int start, int end, CharSequence alternate, int otherStart, int otherEnd,
            List<int[]> blocks) {
        int[] lengths = new int[otherEnd - otherStart + 1];
        int best = 0, left = start, right = otherStart;
        for (int i = start; i < end; i++) {
            int previous = 0;
            for (int j = otherStart; j < otherEnd; j++) {
                int column = j - otherStart + 1;
                int value = lengths[column];
                int length = source.charAt(i) == alternate.charAt(j) ? previous + 1 : 0;
                lengths[column] = length;
                previous = value;
                if (length > best) {
                    best = length;
                    left = i + 1 - length;
                    right = j + 1 - length;
                }
            }
        }
        if (best == 0) return;
        if (start < left && otherStart < right) match(source, start, left, alternate, otherStart, right, blocks);
        blocks.add(new int[] {left, right, best});
        if (left + best < end && right + best < otherEnd) {
            match(source, left + best, end, alternate, right + best, otherEnd, blocks);
        }
    }

    static final class Tokens {
        private final Map<Character, Integer> ids = new HashMap<>();
        private final int cls;
        private final int sep;
        private final int mask;
        private final int unknown;

        Tokens(File directory) throws IOException {
            List<String> vocabulary = Files.readAllLines(new File(directory, "vocab.txt").toPath(), StandardCharsets.UTF_8);
            cls = vocabulary.indexOf("[CLS]");
            sep = vocabulary.indexOf("[SEP]");
            mask = vocabulary.indexOf("[MASK]");
            unknown = vocabulary.indexOf("[UNK]");
            if (vocabulary.size() != VOCABULARY || cls < 0 || sep < 0 || mask < 0 || unknown < 0) {
                throw new IOException("Invalid Mandarin model vocabulary");
            }
            for (int i = 0; i < vocabulary.size(); i++) {
                String token = vocabulary.get(i);
                if (token.length() == 1) ids.put(token.charAt(0), i);
            }
        }

        Masked input(String draft, VoicePhraseHints.Change change) {
            // For the accepted Han-and-punctuation alphabet, BERT emits one token per non-blank character.
            if (!canScore(draft) || change.start < 0 || change.end != change.start + 1 || change.end > draft.length()
                    || change.before.length() != 1 || change.spelling.length() != 1
                    || draft.charAt(change.start) != change.before.charAt(0)) return null;
            int before = ids.getOrDefault(change.before.charAt(0), unknown);
            int after = ids.getOrDefault(change.spelling.charAt(0), unknown);
            if (before == unknown || after == unknown || before == after) return null;
            long[] sequence = new long[draft.length() + 2];
            sequence[0] = cls;
            int size = 1, position = -1;
            for (int i = 0; i < draft.length(); i++) {
                char c = draft.charAt(i);
                if (i == change.start) {
                    position = size;
                    sequence[size++] = mask;
                } else if (!space(c)) sequence[size++] = ids.getOrDefault(c, unknown);
            }
            sequence[size++] = sep;
            return position < 0 ? null : new Masked(java.util.Arrays.copyOf(sequence, size), position, before, after);
        }
    }

    static final class Masked {
        final long[] ids;
        final int position;
        final int before;
        final int after;

        Masked(long[] ids, int position, int before, int after) {
            this.ids = ids;
            this.position = position;
            this.before = before;
            this.after = after;
        }
    }

    static final class Model implements AutoCloseable {
        private final Tokens tokens;
        private final OrtEnvironment environment;
        private final OrtSession session;

        Model(File directory) throws IOException, OrtException {
            tokens = new Tokens(directory);
            environment = OrtEnvironment.getEnvironment();
            try (var options = new OrtSession.SessionOptions()) {
                options.setIntraOpNumThreads(3);
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT);
                session = environment.createSession(new File(directory, "model.fp16.onnx").getAbsolutePath(), options);
            }
        }

        boolean supports(String draft, VoicePhraseHints.Change change) throws OrtException {
            Masked masked = tokens.input(draft, change);
            if (masked == null) return false;
            long[] shape = {1, masked.ids.length};
            long[] active = new long[masked.ids.length];
            java.util.Arrays.fill(active, 1L);
            var typeIds = new long[masked.ids.length];
            try (var input = OnnxTensor.createTensor(environment, LongBuffer.wrap(masked.ids), shape);
                 var attention = OnnxTensor.createTensor(environment, LongBuffer.wrap(active), shape);
                 var types = OnnxTensor.createTensor(environment, LongBuffer.wrap(typeIds), shape);
                 var outputs = session.run(Map.of("input_ids", input, "attention_mask", attention, "token_type_ids", types))) {
                var logits = ((OnnxTensor) outputs.get(0)).getFloatBuffer();
                int start = masked.position * VOCABULARY;
                double old = logits.get(start + masked.before), revised = logits.get(start + masked.after);
                if (Math.rint((revised - old) * 1_000_000) / 1_000_000 < MINIMUM_LOG_ODDS) return false;
                double max = Double.NEGATIVE_INFINITY;
                for (int i = 0; i < VOCABULARY; i++) max = Math.max(max, logits.get(start + i));
                double sum = 0;
                for (int i = 0; i < VOCABULARY; i++) sum += Math.exp(logits.get(start + i) - max);
                return Math.rint(Math.exp(revised - max) / sum * 1_000_000_000) / 1_000_000_000 >= .25;
            }
        }

        @Override public void close() throws OrtException { session.close(); }
    }
}
