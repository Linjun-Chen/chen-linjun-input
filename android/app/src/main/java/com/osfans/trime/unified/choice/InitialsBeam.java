// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.DigestInputStream;
import java.security.NoSuchAlgorithmException;

/**
 * Read the same immutable transition rows as suishen_chat_predict.lua.
 * No Lua execution, second model file, history or app field text. The worker sends
 * back an ordinal only. The Rime filter checks the corresponding original path.
 */
final class InitialsBeam {
    static final String ASSET = "rime/lua/suishen_chat_costs.lua";
    static final int WIDTH = 24, SHORTLIST = 6;
    private static final String CHECKSUM = "2ff7677299b18d7f8e4d3bc8c9eb28a27086f034ad6482e96e71ecf8d751eddb";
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
        if (raw == null || raw.length() < 5 || raw.length() > 12 || raw.startsWith("pp") || raw.startsWith("dm"))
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

    // Only two short layers exist for this call. Reuse the evicted branch,
    // then materialize immutable strings solely for the returned shortlist.
    // Neither this workspace nor the typed letters survive on the decoder.
    private static final class Branch {
        final char[] text;
        int score, weak, missing;
        boolean unsafe;

        Branch(int length) { text = new char[length]; }

        boolean sortsAfter(Branch other, int length, char next) {
            for (int i = 0; i < length; ++i) {
                int diff = text[i] - other.text[i];
                if (diff != 0) return diff > 0;
            }
            return next > other.text[length];
        }
    }

    private static int add(Branch[] dst, int n, Branch parent, int length, char glyph,
            int score, int step, int miss, boolean unsafe) {
        int lo = 0, hi = n;
        while (lo < hi) {
            int i = (lo + hi) >>> 1;
            Branch old = dst[i];
            if (score < old.score || (score == old.score && parent.sortsAfter(old, length, glyph))) lo = i + 1;
            else hi = i;
        }
        if (lo == WIDTH) return n;
        int size = Math.min(n + 1, WIDTH);
        Branch slot = dst[size - 1];
        if (slot == null) slot = new Branch(parent.text.length);
        System.arraycopy(parent.text, 0, slot.text, 0, length);
        slot.text[length] = glyph;
        slot.score = score;
        slot.weak = Math.min(parent.weak, step);
        slot.missing = parent.missing + miss;
        slot.unsafe = unsafe;
        if (lo < size - 1) System.arraycopy(dst, lo, dst, lo + 1, size - lo - 1);
        dst[lo] = slot;
        return size;
    }

    // Match two adjacent Han characters without allocating a substring and a
    // concatenation for every branch. Preserve the first occurrence and offset.
    private static int pair(String row, char first, char second) {
        for (int off = row.indexOf(first); off >= 0 && off + 1 < row.length();
                off = row.indexOf(first, off + 1)) {
            if (row.charAt(off + 1) == second) return off;
        }
        return -1;
    }

    Path[] decode(String code) {
        if (!fits(code)) return new Path[0];
        int length = code.length() + 2;
        Branch[] paths = new Branch[WIDTH], next = new Branch[WIDTH];
        paths[0] = new Branch(length);
        paths[0].text[0] = '〇';
        int count = 1;
        for (int i = 0; i <= code.length(); ++i) {
            if (Thread.currentThread().isInterrupted()) return new Path[0];
            char letter = i == code.length() ? '~' : code.charAt(i);
            int n = 0;
            for (int pos = 0; pos < count; ++pos) {
                Branch p = paths[pos];
                char[] w = p.text;
                String row = follow.find(w[i]);
                int j = row.indexOf(letter);
                if (j < 0) continue;
                int two = i > 0 ? (w[i - 1] << 16) | w[i] : 0;
                String three = i > 0 ? near.find(two) : "";
                String four = i > 1 ? span.find(two) : "";
                char head = four.isEmpty() ? 0 : w[i - 2];
                for (; j < row.length() && row.charAt(j) == letter; j += 4) {
                    char glyph = row.charAt(j + 1);
                    int cost = read(row, j + 2);
                    boolean unsafe = p.unsafe || cost >= 0;
                    if (cost >= 0) cost -= 500;
                    int a = three.indexOf(glyph);
                    int b = four.isEmpty() ? -1 : pair(four, head, glyph);
                    int step = cost + (a < 0 ? 0 : read(three, a + 1)) + (b < 0 ? 0 : read(four, b + 2));
                    int score = p.score + step;
                    if (n == WIDTH && score < next[WIDTH - 1].score) continue;
                    n = add(next, n, p, i + 1, glyph, score, step, i > 0 && a < 0 ? 1 : 0, unsafe);
                }
            }
            if (n == 0) return new Path[0];
            Branch[] swap = paths;
            paths = next;
            next = swap;
            count = n;
        }
        Path[] result = new Path[Math.min(count, SHORTLIST)];
        for (int i = 0; i < result.length; ++i) {
            Branch p = paths[i];
            result[i] = new Path(new String(p.text), p.score, p.weak, p.missing, p.unsafe);
        }
        return result;
    }
}
