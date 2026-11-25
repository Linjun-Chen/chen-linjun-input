// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Prepares a reversible local edit of a single recognized utterance. */
final class DictationEditor {
    private static final String SENTENCE_START = "(^|[。！？!?\\n])[ \\t]*";
    private static final Pattern FILLER = Pattern.compile(SENTENCE_START + "(?i:(?:嗯|呃|um|uh)[，,][ \\t]*)");
    private static final Pattern UNPUNCTUATED_FILLER = Pattern.compile(
        SENTENCE_START + "(?:嗯(?![嗯啊哼唔呃])|呃(?![呃逆]))(?=[\\u3400-\\u9fff]{2})");
    private static final Pattern RESTART = Pattern.compile(
        SENTENCE_START + "(我想|我觉得|我们先|请你|麻烦你)(?:[，, \\t]*\\2)+");
    private static final String NUMBER = "[0-9零〇一二两三四五六七八九十百千万]+(?:[.．点][0-9零〇一二三四五六七八九]+)?";
    private static final String DAY = "(?:周|星期|礼拜)[一二三四五六日天]";
    private static final String DATE = "(?:" + NUMBER + "年)?" + NUMBER + "月" + NUMBER + "[日号]";
    private static final String PERIOD = "(?:凌晨|早上|上午|中午|下午|傍晚|晚上)";
    private static final String CLOCK = PERIOD + "?" + NUMBER + "点(?:半|" + NUMBER + "分)?";
    private static final String UNIT = "(?:块钱|元|块|％|%|个人|人|个|份|张|分钟|小时|天|公里|米|秒)";
    private static final String VALUE = "(?:" + DAY + "|" + DATE + "|" + CLOCK + "|" + NUMBER + UNIT + ")";
    private static final String LEAD = "约在|改到|定在|需要|安排|还要|准备";
    private static final String EXPLICIT_REVISION = "不对|(?:我)?说错了|更正一下";
    private static final String REVISION_GAP = "[ \\t]*(?:[，,][ \\t]*(?:" + EXPLICIT_REVISION
        + "|我是说|应该是|改成)|。[ \\t]*(?:" + EXPLICIT_REVISION + "))[，, \\t]*(?:是[ \\t]*)?";
    private static final String VALUE_END = "(?![0-9零〇一二两三四五六七八九十百千万年月日号点分小时])";
    private static final Pattern CORRECTION = Pattern.compile(
        "(" + LEAD + ")?(" + VALUE + ")" + REVISION_GAP + "(" + LEAD + ")?(" + VALUE + ")" + VALUE_END);
    private static final Pattern REVISION = Pattern.compile(REVISION_GAP);
    private static final Pattern FOLLOW_UP = Pattern.compile(REVISION_GAP + "(" + LEAD + ")?(" + VALUE + ")" + VALUE_END);
    private static final Pattern ASSERTION = Pattern.compile("(?:约在|定在|定到|改在|改到|需要|安排|还要|准备|"
        + "截止|共计|是|为|在|到|要|[：:])[ \\t]*$");
    private static final Pattern QUALIFIED = Pattern.compile("不|没|未|别|勿|无须|无法|除非|如果|假如|"
        + "至少|至多|最多|最少|最晚|最早|大约|或者|之间|取决于|是否");
    private static final Pattern VALUE_TAIL = Pattern.compile("^[ \\t]*(?:左右|之间|以上|以下|以内|以外|以前|以后|"
        + "之前|之后|起|为止|或|到|至|来|多|出发|开始|结束)");
    private static final Pattern VALUE_UNIT = Pattern.compile(NUMBER + "(" + UNIT + ")");
    private static final Pattern VALUE_PERIOD = Pattern.compile("^(" + PERIOD + ")?");
    private static final Pattern ORDINAL = Pattern.compile("第([一二三四五六七八九1-9])(?:点)?[、，,：:][ \\t]*");
    private static final Pattern SEQUENCE = Pattern.compile(
        "(?:^|[。！？!?；;：:\\n])[ \\t]*(首先|其次|最后)[，,：:][ \\t]*");
    private static final List<String> SEQUENCE_WORDS = java.util.Arrays.asList("首先", "其次", "最后");
    private static final Pattern BRAND = Pattern.compile("(?i)(?<![A-Za-z0-9_@./\\\\-])"
        + "(?:google ?drive|git ?hub|sense ?voice|typeless|rime|onnx|k80 +pro)"
        + "(?![A-Za-z0-9_@/\\\\-]|\\.[A-Za-z0-9])");

    private DictationEditor() {}

    static Draft draft(String raw, VoicePhraseHints.Suggestion hint, String terms, boolean tidy) {
        return draft(raw, hint, terms, tidy, Collections.emptySet());
    }

    static Draft draft(String raw, VoicePhraseHints.Suggestion hint, String terms, boolean tidy, Set<String> remembered) {
        Map<String, String> aliases = parseTerms(terms);
        String formatted = format(raw, aliases, tidy);
        if (hint == null || quoted(raw)) return new Draft(raw, formatted, null, null);
        if (tidy && hint.safeText != null) formatted = format(hint.safeText, aliases, true);
        String suggested = format(hint.text, aliases, tidy);
        String rule = tidy ? hint.remainingRule : hint.key;
        if (hint.spellingOnly || (rule != null && remembered.contains(rule))) {
            return new Draft(raw, suggested, null, null);
        }
        return suggested.equals(formatted) ? new Draft(raw, formatted, null, null)
            : new Draft(raw, formatted, suggested, rule);
    }

    private static String format(String text, Map<String, String> terms, boolean tidy) {
        String edited = applyTerms(text, terms);
        if (!tidy || quoted(edited)) return edited;
        String cleaned = FILLER.matcher(edited).replaceAll("$1").trim();
        if (cleaned.isEmpty()) return edited;
        cleaned = UNPUNCTUATED_FILLER.matcher(cleaned).replaceAll("$1");
        cleaned = RESTART.matcher(cleaned).replaceAll("$1$2");
        return formatBrands(formatList(applyCorrections(cleaned)));
    }

    static Map<String, String> parseTerms(String rules) {
        Map<String, String> terms = new LinkedHashMap<>();
        String[] lines = rules.split("\\r?\\n");
        for (int index = 0; index < lines.length; index++) {
            String rule = lines[index].trim();
            if (rule.isEmpty()) continue;
            int equal = rule.indexOf('=');
            String source = equal < 0 ? "" : rule.substring(0, equal).trim();
            String target = equal < 0 ? "" : rule.substring(equal + 1).trim();
            if (source.length() < 2 || source.length() > 48 || target.isEmpty() || target.length() > 48
                || target.indexOf('=') >= 0 || source.equals(target) || terms.containsKey(source)
                || rule.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("请检查第 " + (index + 1) + " 行，每行填写一个“识别写法=正确写法”。");
            }
            terms.put(source, target);
            if (terms.size() > 50) throw new IllegalArgumentException("最多可保存 50 条语音术语。");
        }
        return terms;
    }

    private static String applyTerms(String text, Map<String, String> terms) {
        return applyTerms(text, terms, null);
    }

    static Map<String, Integer> termMatches(String text, String rules) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        applyTerms(text, parseTerms(rules), counts);
        return counts;
    }

    private static String applyTerms(String text, Map<String, String> terms, Map<String, Integer> counts) {
        if (terms.isEmpty() || quoted(text)) return text;
        List<String> sources = new ArrayList<>(terms.keySet());
        sources.sort(Comparator.comparingInt(String::length).reversed());
        StringBuilder pattern = new StringBuilder();
        for (String source : sources) {
            if (pattern.length() != 0) pattern.append('|');
            if (asciiWord(source.charAt(0))) pattern.append("(?<![A-Za-z0-9_@./\\\\-])");
            pattern.append(Pattern.quote(source));
            if (asciiWord(source.charAt(source.length() - 1))) pattern.append("(?![A-Za-z0-9_@/\\\\-]|\\.[A-Za-z0-9])");
        }
        Matcher matches = Pattern.compile(pattern.toString()).matcher(text);
        StringBuffer edited = new StringBuffer();
        while (matches.find()) {
            String source = matches.group();
            if (counts != null) counts.merge(source, 1, Integer::sum);
            matches.appendReplacement(edited, Matcher.quoteReplacement(terms.get(source)));
        }
        return matches.appendTail(edited).toString();
    }

    private static boolean asciiWord(char letter) {
        return letter < 128 && Character.isLetterOrDigit(letter);
    }

    private static boolean quoted(String text) {
        return text.codePoints().anyMatch(ch -> ch == 96 || "“”「」『』\"‘".indexOf(ch) >= 0);
    }

    private static String applyCorrections(String text) {
        Matcher matches = CORRECTION.matcher(text);
        Matcher revision = REVISION.matcher(text);
        Matcher followUp = FOLLOW_UP.matcher(text);
        Matcher tail = VALUE_TAIL.matcher(text);
        StringBuilder corrected = new StringBuilder(text.length());
        int written = 0;
        int next = 0;
        while (matches.find(next)) {
            next = matches.end();
            String before = previousClause(text, matches.start(2));
            String lead = matches.group(1);
            String kind = valueKind(matches.group(2));
            String repeatedLead = matches.group(3);
            String value = matches.group(4);
            boolean certain = (before.trim().isEmpty() || ASSERTION.matcher(before).find())
                && !QUALIFIED.matcher(before).find() && kind.equals(valueKind(value))
                && (repeatedLead == null || repeatedLead.equals(lead));
            while (revision.region(next, text.length()).lookingAt()) {
                if (!followUp.region(next, text.length()).lookingAt()) {
                    certain = false;
                    break;
                }
                repeatedLead = followUp.group(1);
                value = followUp.group(2);
                next = followUp.end();
                certain &= (repeatedLead == null || repeatedLead.equals(lead)) && kind.equals(valueKind(value));
            }
            if (!certain || tail.region(next, text.length()).lookingAt()) continue;
            corrected.append(text, written, matches.start());
            if (lead != null) corrected.append(lead);
            corrected.append(value);
            written = next;
        }
        return corrected.append(text, written, text.length()).toString();
    }

    private static String previousClause(String text, int end) {
        int start = end;
        while (start > 0 && "，,。！？!?；;\n".indexOf(text.charAt(start - 1)) < 0) start--;
        return text.substring(start, end);
    }

    private static String valueKind(String text) {
        if (text.matches(DAY)) return "weekday";
        if (text.matches(DATE)) return text.contains("年") ? "year-month-day" : "month-day";
        if (text.matches(CLOCK)) {
            Matcher period = VALUE_PERIOD.matcher(text);
            return period.find() && period.group(1) != null ? "hour " + period.group(1) : "hour";
        }
        Matcher unit = VALUE_UNIT.matcher(text);
        return unit.matches() ? unit.group(1) : "";
    }

    private static String formatList(String text) {
        Matcher markers = ORDINAL.matcher(text);
        List<Integer> starts = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();
        while (markers.find()) {
            int before = markers.start() - 1;
            while (before >= 0 && Character.isWhitespace(text.charAt(before)) && text.charAt(before) != '\n') before--;
            String boundaries = starts.isEmpty() ? "。！？!?：:\n" : "，,。！？!?；;：:\n";
            if (before >= 0 && boundaries.indexOf(text.charAt(before)) < 0) return text;
            char digit = markers.group(1).charAt(0);
            int ordinal = digit < 128 ? digit - '0' : "一二三四五六七八九".indexOf(digit) + 1;
            if (ordinal != starts.size() + 1) return text;
            starts.add(markers.start());
            ends.add(markers.end());
        }
        if (starts.isEmpty()) return formatSequence(text);
        if (starts.size() < 2) return text;
        StringBuilder result = new StringBuilder(text.length() + starts.size());
        result.append(text.substring(0, starts.get(0)).trim());
        for (int i = 0; i < starts.size(); i++) {
            int to = i + 1 < starts.size() ? starts.get(i + 1) : text.length();
            String content = text.substring(ends.get(i), to).trim();
            if (content.isEmpty() || "，,。！？!?；;：:".indexOf(content.charAt(0)) >= 0) return text;
            if (result.length() != 0) result.append('\n');
            result.append(text, starts.get(i), ends.get(i)).append(content.replaceFirst("[，,；;]$", "。"));
        }
        return result.toString();
    }

    private static String formatSequence(String text) {
        Matcher markers = SEQUENCE.matcher(text);
        List<Integer> starts = new ArrayList<>(3);
        int previousContent = -1;
        while (markers.find()) {
            int count = starts.size();
            if (count == SEQUENCE_WORDS.size() || !markers.group(1).equals(SEQUENCE_WORDS.get(count))
                || (previousContent >= 0 && markers.start() <= previousContent)) return text;
            starts.add(markers.start(1));
            previousContent = markers.end();
        }
        if (starts.size() != SEQUENCE_WORDS.size() || previousContent >= text.length()
            || "，,。！？!?；;：:".indexOf(text.charAt(previousContent)) >= 0) return text;
        StringBuilder result = new StringBuilder(text.length() + starts.size());
        int from = 0;
        for (int start : starts) {
            String paragraph = text.substring(from, start).trim();
            if (!paragraph.isEmpty()) result.append(paragraph).append('\n');
            from = start;
        }
        return result.append(text.substring(from)).toString();
    }

    private static String formatBrands(String text) {
        Matcher terms = BRAND.matcher(text);
        StringBuffer formatted = new StringBuffer();
        while (terms.find()) {
            String key = terms.group().toLowerCase(Locale.ROOT).replace(" ", "");
            String spelling;
            switch (key) {
                case "googledrive": spelling = "Google Drive"; break;
                case "github": spelling = "GitHub"; break;
                case "sensevoice": spelling = "SenseVoice"; break;
                case "typeless": spelling = "Typeless"; break;
                case "rime": spelling = "Rime"; break;
                case "onnx": spelling = "ONNX"; break;
                case "k80pro": spelling = "K80 Pro"; break;
                default: continue;
            }
            if (terms.start() > 0 && han(text.codePointBefore(terms.start()))) spelling = " " + spelling;
            if (terms.end() < text.length() && han(text.codePointAt(terms.end()))) spelling += " ";
            terms.appendReplacement(formatted, Matcher.quoteReplacement(spelling));
        }
        return terms.appendTail(formatted).toString();
    }

    private static boolean han(int codepoint) {
        return Character.UnicodeScript.of(codepoint) == Character.UnicodeScript.HAN;
    }

    static final class Draft {
        final String raw;
        final String formatted;
        final String suggested;
        final String rememberableRule;

        Draft(String raw, String formatted, String suggested, String rememberableRule) {
            this.raw = raw;
            this.formatted = formatted;
            this.suggested = suggested;
            this.rememberableRule = rememberableRule;
        }
    }
}
