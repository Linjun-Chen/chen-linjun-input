// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.DigestInputStream;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Read the same immutable transition rows as suishen_chat_predict.lua.
 * No Lua execution, second model file, history or app field text. The worker sends
 * back an ordinal only. The Rime filter checks the corresponding original path.
 */
final class InitialsBeam {
    static final String ASSET = "rime/lua/suishen_chat_costs.lua";
    static final int WIDTH = 24, SHORTLIST = 6;
    private static final String CHECKSUM = "19ea71a67e3e9b2bf8a999d444f99da0a402e6a0ae17be92fb5d09b67175ceaa";
    private final Rows follow, near, span;

    InitialsBeam(InputStream source) throws IOException {
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException ex) { throw new IOException(ex); }
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new DigestInputStream(source, digest), StandardCharsets.UTF_8))) {
            follow = new Rows(section(in, "follow", 257), 1, 8192);
            near = new Rows(section(in, "near", 1031), 2, 65536);
            span = new Rows(section(in, "span", 509), 2, 32768);
            if (!"}".equals(in.readLine()) || in.readLine() != null) throw new IOException("Unexpected data footer");
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte b : digest.digest()) hex.append(Integer.toHexString((b & 255) | 256).substring(1));
        if (!CHECKSUM.contentEquals(hex)) throw new IOException("Unexpected initials data");
    }

    private static String[] section(BufferedReader in, String name, int buckets) throws IOException {
        String begin = "    " + name + " = directory(" + buckets + ",{";
        String line;
        while ((line = in.readLine()) != null && !line.equals(begin)) {
            if (line.length() > 512) throw new IOException("Unexpected row header");
        }
        if (line == null) throw new IOException("Missing initials table");
        String[] out = new String[buckets];
        for (int i = 0; i < buckets; i++) {
            String prefix = "        [" + (i + 1) + "]=\"";
            line = in.readLine();
            if (line == null || !line.startsWith(prefix) || !line.endsWith("!\",") || line.length() > 8192)
                throw new IOException("Bad initials row");
            out[i] = line.substring(prefix.length(), line.length() - 2);
        }
        if (!"    }),".equals(in.readLine())) throw new IOException("Incomplete initials table");
        return out;
    }

    // Build a compact index once on the loader thread. Beam search no longer scans
    // whole UTF-8 buckets or allocates a lookup string for each history.
    private static final class Rows {
        final int[] keys;
        final String[] values;
        final int mask;

        Rows(String[] blocks, int letters, int capacity) throws IOException {
            keys = new int[capacity];
            values = new String[capacity];
            mask = capacity - 1;
            int count = 0;
            for (String block : blocks) {
                if (block.length() < 1 || block.charAt(0) != '!') throw new IOException("Bad table");
                int from = 1;
                while (from < block.length()) {
                    int end = block.indexOf('!', from);
                    if (end < from + letters || ++count > capacity * 3 / 4) throw new IOException("Bad row");
                    int key = block.charAt(from);
                    if (letters == 2) key = (key << 16) | block.charAt(from + 1);
                    int slot = bucket(key);
                    if (key == 0 || keys[slot] != 0) throw new IOException("Repeated key");
                    keys[slot] = key;
                    values[slot] = block.substring(from + letters, end);
                    from = end + 1;
                }
            }
        }

        private int bucket(int key) {
            int v = key * 0x9e3779b9;
            int slot = (v ^ (v >>> 16)) & mask;
            while (keys[slot] != 0 && keys[slot] != key) slot = (slot + 1) & mask;
            return slot;
        }

        String find(int key) {
            String value = values[bucket(key)];
            return value == null ? "" : value;
        }
    }

    private static int read(String value, int at) {
        return (value.charAt(at) - 35) * 52 + value.charAt(at + 1) - 535;
    }

    static boolean fits(String raw) {
        if (raw == null || raw.length() < 5 || raw.length() > 10 || raw.startsWith("pp") || raw.startsWith("dm"))
            return false;
        for (int i = 0; i < raw.length(); ++i)
            if ("bcdfghjklmnpqrstvwxyz".indexOf(raw.charAt(i)) < 0) return false;
        return !raw.contains("lv") && !raw.contains("nv");
    }

    static final class Path {
        final String text;
        final int score, weak, missing;
        final boolean unsafe;

        Path(String text, int score, int weak, int missing, boolean unsafe) {
            this.text = text; this.score = score; this.weak = weak;
            this.missing = missing; this.unsafe = unsafe;
        }

        String phrase() { return text.substring(1, text.length() - 1); }

        boolean supported(int n) {
            return !unsafe && weak >= -255 && missing <= 3 && score >= -115 * (n + 1);
        }
    }

    private static int add(Path[] dst, int n, Path p) {
        int lo = 0, hi = n;
        while (lo < hi) {
            int i = (lo + hi) >>> 1;
            Path old = dst[i];
            if (p.score < old.score || (p.score == old.score && p.text.compareTo(old.text) > 0)) lo = i + 1;
            else hi = i;
        }
        if (lo == WIDTH) return n;
        int size = Math.min(n + 1, WIDTH);
        System.arraycopy(dst, lo, dst, lo + 1, size - lo - 1);
        dst[lo] = p;
        return size;
    }

    Path[] decode(String code) {
        if (!fits(code)) return new Path[0];
        Path[] paths = new Path[WIDTH];
        paths[0] = new Path("〇", 0, 0, 0, false);
        int count = 1;
        for (int i = 0; i <= code.length(); ++i) {
            if (Thread.currentThread().isInterrupted()) return new Path[0];
            char letter = i == code.length() ? '~' : code.charAt(i);
            int n = 0;
            Path[] next = new Path[WIDTH];
            for (int pos = 0; pos < count; ++pos) {
                Path p = paths[pos];
                String w = p.text;
                String row = follow.find(w.charAt(i));
                int j = row.indexOf(letter);
                if (j < 0) continue;
                int two = i > 0 ? (w.charAt(i - 1) << 16) | w.charAt(i) : 0;
                String three = i > 0 ? near.find(two) : "";
                String four = i > 1 ? span.find(two) : "";
                String head = four.isEmpty() ? "" : w.substring(i - 2, i - 1);
                for (; j < row.length() && row.charAt(j) == letter; j += 4) {
                    char glyph = row.charAt(j + 1);
                    int cost = read(row, j + 2);
                    boolean unsafe = p.unsafe || cost >= 0;
                    if (cost >= 0) cost -= 500;
                    int a = three.indexOf(glyph);
                    int b = four.isEmpty() ? -1 : four.indexOf(head + glyph);
                    int step = cost + (a < 0 ? 0 : read(three, a + 1)) + (b < 0 ? 0 : read(four, b + 2));
                    int score = p.score + step;
                    if (n == WIDTH && score < next[WIDTH - 1].score) continue;
                    n = add(next, n, new Path(w + glyph, score, Math.min(p.weak, step),
                            p.missing + (i > 0 && a < 0 ? 1 : 0), unsafe));
                }
            }
            if (n == 0) return new Path[0];
            paths = next;
            count = n;
        }
        return Arrays.copyOf(paths, Math.min(count, SHORTLIST));
    }
}
