// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

import java.io.*;
import java.util.*;

/** Pure, bounded parsing and policy. Only the current uncommitted spelling and its first
 * seven candidates are visible here. Neither surrounding text nor a learning database is read. */
final class MandarinChoices {
    static final String FULL = "rime_ice", FLY = "double_pinyin_flypy";
    static final class Reading {
        final int unit;
        final String full, fly;
        Reading(int unit, String full, String fly) { this.unit = unit; this.full = full; this.fly = fly; }
    }
    static final class Menu {
        final Reading[] reading;
        final String[] words = new String[7];
        final int[] positions = new int[7];
        final boolean[] allowed = new boolean[7];
        final boolean[] weakEnding = new boolean[7];
        int count;
        Menu(Reading[] units) { reading = units; }
        void add(int rank, String text, boolean safe, boolean weak) {
            positions[count] = rank;
            words[count] = text;
            allowed[count] = safe;
            weakEnding[count++] = weak;
        }
        int choose(float[] scores) {
            if (scores.length != count || count < 2) return 0;
            int winner = 0;
            float second = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < count; i++) {
                if (!Float.isFinite(scores[i])) return 0;
                if (i == 0) continue;
                if (scores[i] > scores[winner]) { second = scores[winner]; winner = i; }
                else second = Math.max(second, scores[i]);
            }
            // Mean log likelihood per character. A near tie always keeps the native ranking.
            if (!allowed[winner] || scores[winner] - second < 0.12f) return 0;
            if (scores[winner] - scores[0] < (weakEnding[winner] ? 0.5f : 0.25f)) return 0;
            return positions[winner];
        }
    }
    private final Map<Character, List<Reading>> codes = new HashMap<>();
    private final Set<String> extendable = new HashSet<>();
    private final int[] pairs;
    private static final Set<String> MATH = new HashSet<>(Arrays.asList(
        "xiabiao","yuxian","cifang","genhaoxia","fanzhengxian","cimi","ziranduishu","changyongduishu",
        "fanyuxian","shangbiao","jiecheng","genhao","delifanggen","jueduizhi","zhengxian","fenzhi",
        "baifenzhi","zhengqie","depingfanggen","qianfenzhi","fanzhengqie","pingfang","lifang","dengyu"));
    private static final Set<String> NUM = new HashSet<>(Arrays.asList(
        "ling","yi","er","liang","san","si","wu","liu","qi","ba","jiu","shi","bai","qian","wan"));

    MandarinChoices(InputStream stream) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(stream))) {
            if (in.readInt()!=0x53434b31) throw new IOException("Unsupported table");
            int n = in.readInt(), m = in.readInt();
            if (n!=8463 || m!=138543) throw new IOException("Wrong dictionary revision");
            for (int i=0; i<n; i++) {
                char key = in.readChar();
                Reading r = new Reading(in.readUnsignedShort(), in.readUTF(), in.readUTF());
                if (r.full.length()<1 || r.full.length()>7) throw new IOException("Invalid reading");
                codes.computeIfAbsent(key, ignored -> new ArrayList<>()).add(r);
                for (int j=1; j<r.full.length(); j++) extendable.add(r.full.substring(0,j));
            }
            pairs = new int[m];
            for (int i=0; i<m; i++) pairs[i] = in.readInt();
            Arrays.sort(pairs);
            if (in.read()!=-1) throw new IOException("Trailing data");
        }
    }

    static boolean valid(String schema, String raw) {
        if (raw==null || raw.length()<8 || raw.length()>36) return false;
        if (FLY.equals(schema)) {
            if (raw.length()>24 || (raw.length()&1)!=0) return false;
        } else if (!FULL.equals(schema) || raw.length()<10) return false;
        for (int i=0; i<raw.length(); i++) if (raw.charAt(i)<'a' || raw.charAt(i)>'z') return false;
        return true;
    }
    // Count exact parses up to two. Ambiguous syllable boundaries, including a Flypy
    // collision on a polyphonic character, leave the engine's own order untouched.
    private int parse(String text, String raw, boolean fly, int i, int off, Reading[] path, int[] budget) {
        if (--budget[0] < 0) return 2;
        if (i == text.length()) return off == raw.length() ? 1 : 0;
        List<Reading> options = codes.get(text.charAt(i));
        if (options==null || off==raw.length()) return 0;
        int ways=0;
        for (Reading r : options) {
            String code = fly ? r.fly : r.full;
            if (code.isEmpty() || !raw.startsWith(code,off)) continue;
            int n=parse(text,raw,fly,i+1,off+code.length(),path,budget);
            if (n>0) {
                path[i]=r;
                if ((ways+=n)>1) return 2;
            }
        }
        return ways;
    }
    private boolean common(String s, int pos) {
        for (int i=Math.max(0,pos-1); i<=pos && i+1<s.length(); i++) {
            if (Arrays.binarySearch(pairs, (s.charAt(i)<<16)|s.charAt(i+1))>=0) return true;
        }
        return false;
    }
    // Do not reinterpret a pronoun, demonstrative or conjunction as a different
    // one merely because other words in this sentence also have alternatives.
    private static final String PRONOUNS="他她它祂";
    // 0 never move, 1 require a wide margin, 2 ordinary same-reading choice.
    private int support(String a, String b) {
        int diff=-1;
        for (int i=0; i<a.length(); i++) if (a.charAt(i)!=b.charAt(i)) {
            char x=a.charAt(i), y=b.charAt(i);
            if ((PRONOUNS.indexOf(x)>=0 && PRONOUNS.indexOf(y)>=0)
                    || (x=='哪' && y=='那') || (x=='那' && y=='哪')
                    || (x=='或' && y=='和') || (x=='和' && y=='或')) return 0;
            diff=diff==-1 ? i : -2;
        }
        if (diff==-2) return 2;
        if (diff<0 || "他她它祂妳你哪那".indexOf(a.charAt(diff))>=0) return 0;
        return common(a,diff) && !common(b,diff) ? 1 : 2;
    }
    private static boolean math(Reading[] path) {
        for (int i=0;i<path.length;i++) {
            if (i+2<path.length && NUM.contains(path[i].full) && "dian".equals(path[i+1].full)
                && NUM.contains(path[i+2].full)) return true;
            StringBuilder code=new StringBuilder();
            for (int j=i; j<Math.min(path.length,i+4); j++) {
                code.append(path[j].full);
                if (MATH.contains(code.toString())) return true;
            }
        }
        return false;
    }
    Menu prepare(String schema, String raw, String[] page) {
        if (!valid(schema, raw) || page==null || page.length<2 || page[0]==null) return null;
        int length=page[0].length();
        if (length<4 || length>12 || raw.length()<length*2) return null;
        boolean fly=FLY.equals(schema);
        if (fly && raw.length()!=length*2) return null;
        Reading[] first=new Reading[length], other=new Reading[length];
        if (parse(page[0],raw,fly,0,0,first,new int[]{96})!=1 || math(first)) return null;
        Menu m=new Menu(first);
        m.add(1,page[0],false,false);
        boolean supported=false;
        boolean partial=!fly && extendable.contains(first[length-1].full);
        outer:for (int i=1;i<Math.min(7,page.length);i++) {
            String word=page[i];
            if (word==null || word.length()!=length) continue;
            for (int k=0;k<m.count;k++) if (word.equals(m.words[k])) continue outer;
            if (parse(word,raw,fly,0,0,other,new int[]{96})!=1) continue;
            for (int j=0;j<length;j++) if (other[j].unit!=first[j].unit) continue outer;
            // The fourth position often follows two incomplete words. Anything
            // deeper in Full Pinyin may veto a decision but cannot take first.
            int evidence=support(page[0],word);
            boolean safe=(fly || i<4) && evidence>0;
            boolean weak=evidence==1 || (!fly && i>=3)
                || (partial && page[0].charAt(length-1)!=word.charAt(length-1));
            m.add(i+1,word,safe,weak);
            supported|=safe;
        }
        return supported ? m : null;
    }
}
