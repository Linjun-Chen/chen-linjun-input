// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** A prefix tree for the current page only. Never read editor text or previous compositions. */
final class SentenceBatch {
    static final int FIRST = 0x3400, END = 0xa000;
    static final class Alphabet {
        private final short[] ids = new short[END - FIRST];
        Alphabet(InputStream stream) throws IOException {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(stream))) {
                if (in.readInt() != 0x53564331) throw new IOException("Invalid Han vocabulary");
                for (int i = 0; i < ids.length; ++i) {
                    int id = in.readUnsignedShort();
                    if (id == 0 || id == 2 || id >= 12288) throw new IOException("Invalid Han id");
                    ids[i] = (short) id;
                }
                if (in.read() != -1) throw new IOException("Unexpected Han vocabulary data");
            }
        }
        int id(char c) { return c >= FIRST && c < END ? ids[c - FIRST] : 1; }
    }

    final long[] nodes, positions, candidates, steps, lengths;
    final byte[] visible;
    final int width;

    private SentenceBatch(int n, long[] labels, long[] depths, int[] parent, long[] chars,
            long[] sources, int count, int width) {
        this.width = width;
        nodes = Arrays.copyOf(labels, n);
        positions = Arrays.copyOf(depths, n);
        visible = new byte[n * n];
        // A step may attend to itself and ancestors only, never a sibling.
        for (int i = 0; i < n; ++i) {
            for (int k = i; k >= 0; k = parent[k]) visible[i * n + k] = 1;
        }
        candidates = chars;
        steps = sources;
        lengths = new long[count];
        Arrays.fill(lengths, width);
    }

    static SentenceBatch of(String[] words, int count, Alphabet alphabet) {
        return count < 2 ? null : encode(words, count, alphabet);
    }

    static SentenceBatch forHint(InitialsChoice hint, Alphabet alphabet) {
        return hint == null ? null : encode(hint.words, hint.count, alphabet);
    }

    private static SentenceBatch encode(String[] words, int count, Alphabet alphabet) {
        if (count < 1 || count > 7 || words.length < count || words[0] == null) return null;
        int width = words[0].length();
        if (width < 4 || width > 12) return null;
        int size = 1 + (width - 1) * count;
        long[] labels = new long[size], depth = new long[size];
        long[] chars = new long[width * count], sources = new long[chars.length];
        int[] parent = new int[size];
        labels[0] = 2; // BOS
        parent[0] = -1;
        int n = 1;
        for (int j = 0; j < count; ++j) {
            String s = words[j];
            if (s == null || s.length() != width) return null;
            int node = 0;
            for (int i = 0; i < width; ++i) {
                int id = alphabet.id(s.charAt(i));
                if (id <= 2) return null;
                chars[j * width + i] = id;
                sources[j * width + i] = node;
                if (i == width - 1) break; // No predictions after the last character.
                int child = 1;
                while (child < n && (parent[child] != node || labels[child] != id)) ++child;
                if (child == n) {
                    labels[n] = id;
                    depth[n] = i + 1;
                    parent[n++] = node;
                }
                node = child;
            }
        }
        return new SentenceBatch(n, labels, depth, parent, chars, sources, count, width);
    }
}
