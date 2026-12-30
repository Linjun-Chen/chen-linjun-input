// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final Pattern FILLER_ONLY = Pattern.compile(
        "^(?:嗯|呃|啊|那个)(?:[，,。.…、!?！？\\s]+(?:嗯|呃|啊|那个))+[，,。.…、!?！？\\s]*$");
    private static final Pattern HESITATION = Pattern.compile(
        SENTENCE_START + "(?:嗯那个|呃那个|那个那个)[，, \\t]+");
    private static final Pattern RESTART_PRONOUN = Pattern.compile("^我{3,}(?=觉得|想|打算|希望|准备)");
    private static final Pattern REPEATED_MARKER = Pattern.compile(
        "^就是说([\\u3400-\\u9fff]{2,18}?)吧?[，, \\t]+就是说(?=[\\u3400-\\u9fff]{2})");
    private static final Pattern KEEP_LAST_INSTRUCTION = Pattern.compile(
        "^我是说[，, \\t]*((?:把|请|先)[^。！？\\n]+?)[，, \\t]+前面那句不要[。.]?$");
    private static final String NUMBER = "[0-9零〇一二两三四五六七八九十百千万]+(?:[.．点][0-9零〇一二三四五六七八九]+)?";
    private static final String DAY = "(?:周|星期|礼拜)[一二三四五六日天]";
    private static final String DATE = "(?:" + NUMBER + "年)?" + NUMBER + "月" + NUMBER + "[日号]";
    private static final String PERIOD = "(?:凌晨|早上|上午|中午|下午|傍晚|晚上)";
    private static final String CLOCK = PERIOD + "?" + NUMBER + "点(?:半|" + NUMBER + "分)?";
    private static final String DIGITAL_CLOCK = "(?:[01]?[0-9]|2[0-3])[:：][0-5][0-9]";
    private static final String UNIT = "(?:块钱|美元|港元|欧元|元|块|％|%|个人|人|个|份|张|分钟|小时|天|"
        + "公里|厘米|毫米|米|秒|千克|公斤|毫克|克|毫升|升|摄氏度)";
    private static final String VALUE = "(?:" + DAY + "|" + DATE + "|" + CLOCK + "|(?<![0-9.:：])"
        + DIGITAL_CLOCK + "|" + NUMBER + "[ \\t]*" + UNIT + ")";
    private static final String LEAD = "约在|改到|定在|需要|安排|还要|准备";
    private static final String SPOKEN_REVISION = "[啊阿呃](?:不对|不是)|(?:我)?说错了";
    private static final String EXPLICIT_REVISION = "不对|" + SPOKEN_REVISION + "|更正一下";
    private static final String REVISION_GAP = "[ \\t]*(?:[，,][ \\t]*(?:" + EXPLICIT_REVISION
        + "|我是说|应该是|改成)|[。.][ \\t]*(?:" + EXPLICIT_REVISION + ")|[ \\t]+(?:" + EXPLICIT_REVISION
        + ")(?=[，, \\t])|(?:" + SPOKEN_REVISION + "))[，, \\t]*(?:是[ \\t]*)?";
    private static final String VALUE_END = "(?![0-9零〇一二两三四五六七八九十百千万年月日号点分小时]|[:：.．][0-9])";
    private static final Pattern CORRECTION = Pattern.compile(
        "(" + LEAD + ")?(" + VALUE + ")" + REVISION_GAP + "(" + LEAD + ")?(" + VALUE + ")" + VALUE_END);
    private static final Pattern REVISION = Pattern.compile(REVISION_GAP);
    private static final Pattern FOLLOW_UP = Pattern.compile(REVISION_GAP + "(" + LEAD + ")?(" + VALUE + ")" + VALUE_END);
    private static final Pattern ASSERTION = Pattern.compile("(?:约在|定在|定到|改在|改到|需要|安排|还要|准备|"
        + "截止|共计|是|为|在|到|要|[：:])[ \\t]*$");
    private static final Pattern QUALIFIED = Pattern.compile("不|没|未|别|勿|无须|无法|除非|如果|假如|"
        + "至少|至多|最多|最少|最晚|最早|大约|或者|之间|取决于|是否");
    private static final Pattern RANGE_PREFIX = Pattern.compile(VALUE + "[ \\t]*(?:[-–—~～]|到|至)[ \\t]*$");
    private static final Pattern VALUE_TAIL = Pattern.compile("^[ \\t]*(?:左右|之间|以上|以下|以内|以外|以前|以后|"
        + "之前|之后|起|为止|或|到|至|来|多|出发|开始|结束|[-–—~～][ \\t]*[0-9零〇一二两三四五六七八九十])");
    private static final Pattern VALUE_UNIT = Pattern.compile(NUMBER + "[ \\t]*(" + UNIT + ")");
    private static final Pattern VALUE_PERIOD = Pattern.compile("^(" + PERIOD + ")?");
    private static final Pattern INLINE_ORDINAL = Pattern.compile(
        "(?:^|(?<=[，,。；;：:\\n]))[ \\t]*第([一二三四五六七八九1-9])点(?![0-9零〇一二两三四五六七八九十])"
            + "(?=[\\u3400-\\u9fff])([^，,。；;：:\\n]+)[。.]?");
    private static final Pattern INLINE_SEQUENCE = Pattern.compile(
        "^首先[，, \\t]*([^，,。；;\\n]+)[，,；;]+然后[，, \\t]*([^，,。；;\\n]+)[，,；;]+最后[，, \\t]*([^，,。；;\\n]+)[。.]?$");
    private static final Pattern NAMED_LIST = Pattern.compile("^((?:要做的事|待办事项)有)[：:]([^。！？!?\\n]+)[。.]?$");
    private static final Pattern ORDINAL = Pattern.compile("第([一二三四五六七八九1-9])(?:点)?[、，,：:][ \\t]*");
    private static final Pattern DIAL_REVISION = Pattern.compile("^打[ \\t]*[0-9]{3,11}" + REVISION_GAP + "([0-9]{3,11})([。.]?)$");
    private static final Pattern BUDGET_REVISION = Pattern.compile(
        "^(预算(?:是|为))(" + NUMBER + ")([千万])" + REVISION_GAP + "(" + NUMBER + ")\\3([。.]?)$");
    private static final Pattern NORMALIZE_CLOCK = Pattern.compile(
        "(上午|下午|中午|晚上)([一二两三四五六七八九十]{1,3})点半(?!以前|以后|之前|之后|左右|到|至)");
    private static final Pattern NORMALIZE_COST = Pattern.compile(
        "(?<=花了|花了大概|花了约|花费了|花费约)([一二两三四五六七八九][千百](?:[一二两三四五六七八九]百)?"
            + "(?:[一二两三四五六七八九]十)?[一二两三四五六七八九]?)(?=块钱|块|元)");
    private static final Pattern SEQUENCE = Pattern.compile(
        "(?:^|[。！？!?；;：:\\n])[ \\t]*(首先|其次|最后)[，,：:][ \\t]*");
    private static final List<String> SEQUENCE_WORDS = java.util.Arrays.asList("首先", "其次", "最后");
    private static final Pattern BRAND = Pattern.compile("(?i)(?<![A-Za-z0-9_@./\\\\-])"
        + "(?:google ?drive|git ?hub|sense ?voice|typeless|rime|onnx|k80 +pro"
        + "|wi[ -]?fi|usb|cpu|gpu|pdf|hdmi|html|bluetooth|iphone|ipad|macbook|youtube|chat ?gpt)"
        + "(?![A-Za-z0-9_@/\\\\-]|\\.[A-Za-z0-9])");
    private static final Pattern VERBATIM_REQUEST = Pattern.compile(
        "^[ \\t　]*(?:(?:请|請)?[ \\t　]*(?:(?:保持|保留)原文|按原文(?:记录|記錄|抄录|抄錄|复述|複述)"
        + "|逐字(?:记录|記錄|照录|照錄)|照[抄录錄])|(?i:(?:please[ \\t]+)?(?:keep the original wording|transcribe verbatim)))"
        + "(?=$|[ \\t　，,。.!！？?：:；;\\r\\n]|公式|算式|方程)");
    // A short dictation can end with the request instead of beginning with it.
    // Match a self-contained instruction, not arbitrary prose containing "原样".
    private static final String LITERAL_SPELLING =
        "(?:(?:请|請)?(?:保持原样|保留原样|原样(?:保留|输入|记录)|保留(?:所有|中间的?)?空格)"
        + "|(?i:(?:please +)?(?:preserve (?:all )?spaces|keep (?:the )?(?:spaces|original spacing)|"
        + "keep (?:it|this) as[ -]is|leave it as[ -]is)))";
    private static final Pattern LITERAL_EDGE = Pattern.compile(
        "(?:^ *" + LITERAL_SPELLING + "(?=$|[ ，。,.!！？?：:；;])"
        + "|[ ，。,.!！？?：:；;]" + LITERAL_SPELLING + "[ 。.!！?？]*$)");
    private static final Pattern ASCII_TOKEN = Pattern.compile("[A-Za-z0-9_@./:\\\\+'%&=#?~!$*-]+");
    private static final Pattern ENGLISH_WORD = Pattern.compile("[A-Za-z]+(?:'[A-Za-z]+)*[.!?]?");
    // Some bilingual recognizers insert a Western word break after Chinese punctuation.
    // Only remove plain spaces adjacent to Han. Keep lists, tabs, indentation and English.
    private static final Pattern HAN_PUNCTUATION_GAP = Pattern.compile(
        "(?<=[，。！？；：]) +(?=[\\u3400-\\u9fff])|(?<=[\\u3400-\\u9fff]) +(?=[，。！？；：])");
    // The unformatted draft may lose a single ASR separator next to Chinese
    // punctuation. No word edits, ASCII punctuation, multi-space gaps or newlines.
    private static final Pattern DECODER_SPACE = Pattern.compile(
        "(?<=[，。！？；：、]) (?=[\\u3400-\\u9fff])|(?<=[\\u3400-\\u9fff]) (?=[，。！？；：、])");
    private static final Pattern ENGLISH_ALIAS = Pattern.compile("[A-Za-z][A-Za-z0-9]*(?:[ \\t]+[A-Za-z0-9]+)*");

    private DictationEditor() {}

    static Draft draft(String raw, VoicePhraseHints.Suggestion hint, String terms, boolean tidy) {
        return draft(raw, hint, terms, tidy, false, false);
    }

    static Draft draft(String raw, VoicePhraseHints.Suggestion hint, String terms, boolean tidy,
            boolean normalizeNumbers, boolean mixedSpacing) {
        return new Draft(raw, hint, parseTerms(terms), tidy, normalizeNumbers, mixedSpacing);
    }

    private static String format(String text, Map<String, String> terms, boolean tidy, boolean normalizeNumbers, boolean mixedSpacing) {
        String edited = applyTerms(text, terms);
        if (!tidy || preserveOriginal(edited)) return edited;
        if (FILLER_ONLY.matcher(edited.trim()).matches()) return "";
        String cleaned = HESITATION.matcher(edited).replaceAll("$1");
        cleaned = FILLER.matcher(cleaned).replaceAll("$1").trim();
        if (cleaned.isEmpty()) return edited;
        cleaned = UNPUNCTUATED_FILLER.matcher(cleaned).replaceAll("$1");
        cleaned = RESTART_PRONOUN.matcher(cleaned).replaceFirst("我");
        cleaned = RESTART.matcher(cleaned).replaceAll("$1$2");
        cleaned = REPEATED_MARKER.matcher(cleaned).replaceFirst("$1");
        if (normalizedLength(cleaned) * 2 < normalizedLength(edited)) cleaned = edited;
        String formula = SpokenFormula.format(cleaned);
        if (!formula.equals(cleaned)) return formula;
        cleaned = KEEP_LAST_INSTRUCTION.matcher(cleaned).replaceFirst("$1");
        cleaned = applyCorrections(cleaned);
        cleaned = DIAL_REVISION.matcher(cleaned).replaceFirst("打 $1$2");
        cleaned = BUDGET_REVISION.matcher(cleaned).replaceFirst("$1$4$3$5");
        cleaned = formatBrands(formatList(cleaned), terms, mixedSpacing);
        if (normalizeNumbers) cleaned = normalizeNumbers(cleaned);
        if (mixedSpacing) {
            cleaned = HAN_PUNCTUATION_GAP.matcher(cleaned).replaceAll("");
            cleaned = spaceMixedWords(cleaned);
        }
        // The recognizer usually supplies punctuation. Complete only Han prose, leaving URLs and codes intact.
        return !cleaned.isEmpty() && han(cleaned.codePointBefore(cleaned.length())) ? cleaned + "。" : cleaned;
    }

    private static long normalizedLength(String text) {
        return text.codePoints().filter(Character::isLetterOrDigit).count();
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
        if (terms.isEmpty() || preserveOriginal(text)) return text;
        Map<String, String> flexible = new LinkedHashMap<>();
        for (String source : terms.keySet()) {
            if (!ENGLISH_ALIAS.matcher(source).matches()) continue;
            String key = englishAliasKey(source);
            if (!flexible.containsKey(key)) flexible.put(key, source);
            else if (!terms.get(source).equals(terms.get(flexible.get(key)))) flexible.put(key, null);
        }
        List<String> sources = new ArrayList<>(terms.keySet());
        sources.sort(Comparator.comparingInt((String source) -> englishAliasKey(source).length()).reversed());
        StringBuilder pattern = new StringBuilder();
        for (String source : sources) {
            String key = englishAliasKey(source);
            String flexibleSource = flexible.get(key);
            if (flexibleSource != null && !source.equals(flexibleSource)) continue;
            if (pattern.length() != 0) pattern.append('|');
            if (asciiWord(source.charAt(0))) pattern.append("(?<![A-Za-z0-9_@./\\\\+'’=&-])");
            if (flexibleSource == null) {
                pattern.append(Pattern.quote(source));
            } else {
                // The key contains only ASCII letters, digits and single spaces.
                pattern.append("(?i:").append(key.replace(" ", "[ \\t]+")).append(')');
            }
            if (asciiWord(source.charAt(source.length() - 1))) {
                pattern.append("(?![A-Za-z0-9_@/\\\\+'’=&-]|\\.[A-Za-z0-9])");
            }
        }
        Matcher matches = Pattern.compile(pattern.toString()).matcher(text);
        StringBuffer edited = new StringBuffer();
        while (matches.find()) {
            String source = matches.group();
            if (!terms.containsKey(source)) source = flexible.get(englishAliasKey(source));
            String target = terms.get(source);
            if (target == null || VoiceFixes.protectedAt(text, matches.start(), matches.end())
                || VoiceFixes.alreadyWritten(text, matches.start(), matches.end(), target)) continue;
            if (counts != null) counts.merge(source, 1, Integer::sum);
            matches.appendReplacement(edited, Matcher.quoteReplacement(terms.get(source)));
        }
        return matches.appendTail(edited).toString();
    }

    private static String englishAliasKey(String source) {
        return source.toLowerCase(Locale.ROOT).replaceAll("[ \\t]+", " ");
    }

    private static boolean asciiWord(char letter) {
        return letter < 128 && Character.isLetterOrDigit(letter);
    }

    static boolean preserveOriginal(String text) {
        if (VERBATIM_REQUEST.matcher(text).lookingAt()) return true;
        if (text.length() <= 512 && LITERAL_EDGE.matcher(text).find()) return true;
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
            boolean clearTimeOrDay = kind.startsWith("hour ") || kind.equals("weekday") || kind.equals("digital-clock");
            boolean clearSubject = before.matches("[ \\t]*(?:我|我们|咱们|你|你们|他|她|他们)?(?:今天|明天|后天|到时)?[ \\t]*");
            String correctedKind = valueKind(value);
            boolean changedPeriod = clearSubject && lead == null && kind.startsWith("hour ")
                && correctedKind.startsWith("hour ") && !kind.equals(correctedKind)
                && !revision.region(next, text.length()).lookingAt();
            boolean certain = (before.trim().isEmpty() || ASSERTION.matcher(before).find() || clearTimeOrDay && clearSubject)
                && !QUALIFIED.matcher(before).find() && !RANGE_PREFIX.matcher(before).find()
                && (kind.equals(correctedKind) || changedPeriod)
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
        if (text.matches(DIGITAL_CLOCK)) return "digital-clock";
        Matcher unit = VALUE_UNIT.matcher(text);
        return unit.matches() ? unit.group(1).replace('％', '%') : "";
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
        if (starts.isEmpty()) return formatInlineList(formatSequence(text));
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

    private static String formatInlineList(String text) {
        Matcher sequence = INLINE_SEQUENCE.matcher(text);
        if (sequence.matches()) {
            List<String> items = java.util.Arrays.asList(sequence.group(1), sequence.group(2), sequence.group(3));
            if (items.stream().noneMatch(item -> item.trim().isEmpty())) return numbered("", items);
        }
        Matcher named = NAMED_LIST.matcher(text);
        if (named.matches()) {
            List<String> items = java.util.Arrays.asList(named.group(2).split("、", -1));
            if (items.size() >= 2 && items.stream().noneMatch(item -> item.trim().isEmpty())) return numbered(named.group(1) + "：", items);
        }
        Matcher markers = INLINE_ORDINAL.matcher(text);
        List<String> items = new ArrayList<>();
        int end = 0;
        while (markers.find()) {
            if ((end == 0 && markers.start() != 0) || (end != 0 && !text.substring(end, markers.start()).matches("[，,。；;：:\\n]"))
                || "一二三四五六七八九123456789".indexOf(markers.group(1)) % 9 != items.size()) return text;
            items.add(markers.group(2));
            end = markers.end();
        }
        return items.size() >= 2 && end == text.length() ? numbered("", items) : text;
    }

    private static String numbered(String title, List<String> items) {
        StringBuilder output = new StringBuilder(title);
        for (int i = 0; i < items.size(); i++) {
            if (output.length() != 0) output.append('\n');
            String item = items.get(i).trim();
            output.append(i + 1).append(". ").append(item);
            if ("。！？.!?".indexOf(item.charAt(item.length() - 1)) < 0) output.append('。');
        }
        return output.toString();
    }

    private static String normalizeNumbers(String text) {
        Matcher clock = NORMALIZE_CLOCK.matcher(text);
        StringBuffer output = new StringBuffer();
        while (clock.find()) {
            int hour = chineseNumber(clock.group(2));
            if (hour < 1 || hour > 12 || (clock.group(1).equals("中午") && hour != 12)) continue;
            if (clock.group(1).equals("上午") && hour == 12) continue;
            if (!clock.group(1).equals("上午") && hour != 12) hour += 12;
            replaceNumber(clock, output, text, hour + ":30");
        }
        String withClock = clock.appendTail(output).toString();
        output.setLength(0);
        Matcher cost = NORMALIZE_COST.matcher(withClock);
        while (cost.find()) {
            int amount = chineseNumber(cost.group(1));
            if (amount <= 0) continue;
            replaceNumber(cost, output, withClock, Integer.toString(amount));
        }
        return cost.appendTail(output).toString();
    }

    private static void replaceNumber(Matcher match, StringBuffer text, String input, String value) {
        String before = match.start() > 0 && han(input.codePointBefore(match.start())) ? " " : "";
        String after = match.end() < input.length() && han(input.codePointAt(match.end())) ? " " : "";
        match.appendReplacement(text, Matcher.quoteReplacement(before + value + after));
    }

    private static int chineseNumber(String value) {
        int subtotal = 0, digit = 0, previousUnit = 10000;
        for (int i = 0; i < value.length(); i++) {
            char letter = value.charAt(i);
            int unit;
            switch (letter) {
                case '千': unit = 1000; break;
                case '百': unit = 100; break;
                case '十': unit = 10; break;
                default: unit = 0;
            }
            if (unit == 0) {
                if (digit != 0) return -1;
                digit = letter == '两' ? 2 : "零一二三四五六七八九".indexOf(letter);
                if (digit < 1) return -1;
            } else {
                if (unit >= previousUnit || digit == 0 && (i != 0 || unit != 10)) return -1;
                subtotal += (digit == 0 ? 1 : digit) * unit;
                previousUnit = unit;
                digit = 0;
            }
        }
        // A missing place in colloquial amounts such as 两千三 is ambiguous.
        return digit != 0 && previousUnit > 10 && subtotal != 0 ? -1 : subtotal + digit;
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

    private static boolean userSpelling(String text, int start, int end, Map<String, String> aliases) {
        for (String target : aliases.values()) {
            if (VoiceFixes.alreadyWritten(text, start, end, target)) return true;
        }
        return false;
    }

    private static String formatBrands(String text, Map<String, String> aliases, boolean mixedSpacing) {
        Matcher terms = BRAND.matcher(text);
        StringBuffer formatted = new StringBuffer();
        while (terms.find()) {
            if (VoiceFixes.protectedAt(text, terms.start(), terms.end())
                    || userSpelling(text, terms.start(), terms.end(), aliases)) continue;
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
                case "wifi": case "wi-fi": spelling = "Wi-Fi"; break;
                case "usb": case "cpu": case "gpu": case "pdf": case "hdmi": case "html":
                    spelling = key.toUpperCase(Locale.ROOT); break;
                case "bluetooth": spelling = "Bluetooth"; break;
                case "iphone": spelling = "iPhone"; break;
                case "ipad": spelling = "iPad"; break;
                case "macbook": spelling = "MacBook"; break;
                case "youtube": spelling = "YouTube"; break;
                case "chatgpt": spelling = "ChatGPT"; break;
                default: continue;
            }
            if (mixedSpacing) {
                if (terms.start() > 0 && han(text.codePointBefore(terms.start()))) spelling = " " + spelling;
                if (terms.end() < text.length() && han(text.codePointAt(terms.end()))) spelling += " ";
            }
            terms.appendReplacement(formatted, Matcher.quoteReplacement(spelling));
        }
        return terms.appendTail(formatted).toString();
    }

    private static boolean han(int codepoint) {
        return Character.UnicodeScript.of(codepoint) == Character.UnicodeScript.HAN;
    }

    private static String spaceMixedWords(String text) {
        Matcher tokens = ASCII_TOKEN.matcher(text);
        StringBuilder spaced = new StringBuilder();
        while (tokens.find()) {
            String token = tokens.group();
            if (!ENGLISH_WORD.matcher(token).matches()
                    || VoiceFixes.protectedAt(text, tokens.start(), tokens.end())) continue;
            boolean before = tokens.start() > 0 && han(text.codePointBefore(tokens.start()));
            boolean after = tokens.end() < text.length() && han(text.codePointAt(tokens.end()));
            if (before || after) {
                tokens.appendReplacement(spaced, Matcher.quoteReplacement(
                    (before ? " " : "") + token + (after ? " " : "")));
            }
        }
        return tokens.appendTail(spaced).toString();
    }

    static final class Draft {
        final String raw;
        final String direct;
        final String formatted;
        final boolean formulaSuggestion;
        final boolean numberSuggestion;
        final boolean letterSuggestion;
        final boolean mandarinSuggestion;
        final boolean spellingSuggestion;
        final boolean personalSuggestion;
        private final List<VoicePhraseHints.Change> formulas;
        private final VoicePhraseHints.Suggestion hint;
        private final Map<String, String> aliases;
        private final boolean tidy;
        private final boolean normalizeNumbers;
        private final boolean mixedSpacing;

        Draft(String raw, VoicePhraseHints.Suggestion hint, Map<String, String> aliases,
                boolean tidy, boolean normalizeNumbers, boolean mixedSpacing) {
            this(raw, hint, aliases, tidy, normalizeNumbers, mixedSpacing, null, false, false);
        }

        private Draft(String raw, VoicePhraseHints.Suggestion hint, Map<String, String> aliases,
                boolean tidy, boolean normalizeNumbers, boolean mixedSpacing,
                List<VoicePhraseHints.Change> reviewed, boolean letterReview, boolean mandarinReview) {
            this(raw, hint, aliases, tidy, normalizeNumbers, mixedSpacing, reviewed, letterReview, mandarinReview, false);
        }

        private Draft(String raw, VoicePhraseHints.Suggestion hint, Map<String, String> aliases,
                boolean tidy, boolean normalizeNumbers, boolean mixedSpacing,
                List<VoicePhraseHints.Change> reviewed, boolean letterReview, boolean mandarinReview, boolean spellingReview) {
            this.raw = raw;
            // Audio review and suggestions store offsets in raw. Leave it intact.
            this.direct = tidy && mixedSpacing && raw.indexOf(' ') >= 0 && !preserveOriginal(raw)
                ? DECODER_SPACE.matcher(raw).replaceAll("") : raw;
            this.aliases = aliases;
            this.tidy = tidy;
            this.normalizeNumbers = normalizeNumbers;
            this.mixedSpacing = mixedSpacing;
            formatted = format(raw, aliases, tidy, normalizeNumbers, mixedSpacing);
            boolean canSuggest = !formatted.isEmpty() && !preserveOriginal(raw);
            numberSuggestion = reviewed != null && !reviewed.isEmpty() && !letterReview;
            letterSuggestion = reviewed != null && !reviewed.isEmpty() && letterReview;
            mandarinSuggestion = mandarinReview;
            spellingSuggestion = spellingReview;
            boolean unchanged = canSuggest && tidy && applyTerms(raw, aliases).equals(raw);
            formulas = reviewed != null ? reviewed
                : unchanged ? SpokenFormula.suggestCorrections(raw)
                : List.of();
            formulaSuggestion = !formulas.isEmpty();
            VoicePhraseHints.Suggestion proposed = canSuggest && !formulaSuggestion ? hint : null;
            boolean personal = false;
            if (proposed == null && unchanged && !formulaSuggestion && !aliases.isEmpty()) {
                VoicePhraseHints.Suggestion candidate = VoiceFixes.suggest(raw, aliases);
                if (candidate != null && applyTerms(candidate.text, aliases).equals(candidate.text)
                        && !format(candidate.text, aliases, true, normalizeNumbers, mixedSpacing).equals(formatted)) {
                    proposed = candidate;
                    personal = true;
                }
            }
            personalSuggestion = personal;
            this.hint = proposed;
        }

        private boolean canReviewFormula() {
            return !formulaSuggestion && canReviewText();
        }

        private boolean canReviewText() {
            return tidy && !preserveOriginal(raw) && applyTerms(raw, aliases).equals(raw);
        }

        boolean canReviewNumbers() {
            return canReviewFormula() && SpokenFormula.canRecheckNumber(raw, formatted);
        }

        boolean canReviewEnergyUnit() {
            return canReviewFormula() && SpokenFormula.canRecheckEnergyUnit(raw);
        }

        Draft withEnergyUnitReview(String spoken) {
            if (spoken.isEmpty() || !canReviewEnergyUnit()) return this;
            return withFormulaReview(SpokenFormula.recheckedEnergyUnit(raw, formatted, spoken), true);
        }

        boolean canReviewLetterScript() {
            if (reheardFormula() || formulas.size() > 1 || !canReviewText()) return false;
            return !formulaSuggestion && (SpokenFormula.canRecheckSpokenLetters(raw)
                    || SpokenFormula.canRecheckMeasuredResult(raw))
                || SpokenFormula.canRecheckFractionVariable(raw, formulaSuggestion ? formulas.get(0) : null);
        }

        boolean canReviewFractionWithPaddedTail() {
            return !reheardFormula() && formulaSuggestion && formulas.size() == 1 && canReviewText()
                && SpokenFormula.canRecheckFractionVariable(raw, formulas.get(0));
        }

        boolean canReviewMultiplier() {
            return canReviewNumbers() && SpokenFormula.canRecheckMultiplier(raw, formatted);
        }

        boolean canReviewWithShorterTail() {
            return canReviewNumbers() && SpokenFormula.canRecheckEnglishResult(raw, formatted);
        }

        Draft withNumberReview(String spoken) {
            if (spoken.isEmpty() || !canReviewNumbers()) return this;
            VoicePhraseHints.Change correction = SpokenFormula.recheckedNumber(raw, formatted, spoken);
            return withFormulaReview(correction, false);
        }

        boolean canReviewAbsolutePlaceValue() {
            return canReviewFormula() && SpokenFormula.canReviewAbsolutePlaceValue(raw, formatted);
        }

        Draft withAbsolutePlaceValueCrossCheck(String spoken, String independent) {
            if (!canReviewFormula()) return this;
            return withFormulaReview(SpokenFormula.crossCheckedAbsolutePlaceValue(raw, formatted, spoken, independent), false);
        }

        boolean canReviewGroupedMultiplier() {
            return reviewableGroupedMultiplier() != null;
        }

        private SpokenFormula.GroupedMultiplierReading reviewableGroupedMultiplier() {
            return !reheardFormula() && formulas.size() <= 1 && canReviewText()
                ? SpokenFormula.groupedMultiplierReading(raw, true) : null;
        }

        boolean supportsOppositeGroupedOperator(String spoken) {
            var primary = reviewableGroupedMultiplier();
            return primary != null && supportsOppositeGroupedOperator(primary, spoken);
        }

        private static boolean supportsOppositeGroupedOperator(
                SpokenFormula.GroupedMultiplierReading primary, String spoken) {
            var reading = SpokenFormula.groupedMultiplierReading(spoken, false);
            return reading != null && reading.multiplication != primary.multiplication
                && primary.formula.equals(reading.formula);
        }

        Draft withGroupedMultiplierReview(String spoken, String independent) {
            var primary = reviewableGroupedMultiplier();
            if (primary == null || !supportsOppositeGroupedOperator(primary, spoken)
                    || !supportsOppositeGroupedOperator(primary, independent)) return this;

            if (primary.multiplication && formulaSuggestion) {
                BitSet choice = new BitSet();
                choice.set(0);
                if (primary.formula.equals(withAcceptedTerms(choice))) {
                    return new Draft(raw, hint, aliases, tidy, normalizeNumbers, mixedSpacing, List.of(), false, false);
                }
            } else if (!primary.multiplication && !formulaSuggestion && formatted.equals(raw)) {
                return withFormulaReview(new VoicePhraseHints.Change(0, formatted.length(), formatted, primary.formula), true);
            }
            return this;
        }

        Draft withLetterScriptReview(String spoken) {
            if (spoken.isEmpty() || !canReviewLetterScript()) return this;
            List<VoicePhraseHints.Change> choices = SpokenFormula.recheckedFractionVariable(raw, formatted, spoken);
            if (!choices.isEmpty()) {
                return new Draft(raw, hint, aliases, tidy, normalizeNumbers, mixedSpacing, choices, true, false);
            }
            if (formulaSuggestion) return this;
            VoicePhraseHints.Change correction = SpokenFormula.recheckedSpokenLetters(raw, formatted, spoken);
            if (correction == null) correction = SpokenFormula.recheckedMeasuredResult(raw, formatted, spoken);
            return withFormulaReview(correction, true);
        }

        private Draft withFormulaReview(VoicePhraseHints.Change correction, boolean letterReview) {
            return correction == null ? this
                : new Draft(raw, hint, aliases, tidy, normalizeNumbers, mixedSpacing, List.of(correction), letterReview, false);
        }

        private boolean acceptsSpellingReview(String decoderText, int frames) {
            return hint == null && !formulaSuggestion && !formatted.isEmpty() && canReviewText()
                && SpellingReview.eligible(decoderText, raw, frames) && SpokenFormula.format(raw).equals(raw);
        }

        // Both background preparation and Format take this path. A complete local
        // case suggestion needs no second audio pass. Keep a supplied second
        // transcript independently verifiable, including one-letter differences.
        boolean canReviewSpelling(String decoderText, int frames) {
            return acceptsSpellingReview(decoderText, frames) && withLocalSpelling(decoderText) == this;
        }

        Draft withSpellingReview(String decoderText, int frames, String heard) {
            if (!acceptsSpellingReview(decoderText, frames)) return this;
            return withCheckedSpelling(SpellingReview.compare(decoderText, raw, heard));
        }

        Draft withLocalSpelling(String decoderText) {
            if (hint != null || formulaSuggestion || formatted.isEmpty() || !canReviewText()
                    || !SpokenFormula.format(raw).equals(raw)) return this;
            VoicePhraseHints.Change change = SpellingReview.casing(decoderText, raw);
            if (change == null) change = SpellingFragments.suggest(decoderText, raw);
            if (change == null || userSpelling(raw, change.start, change.end, aliases)) return this;
            for (String target : aliases.values()) {
                if (target.equalsIgnoreCase(change.before) || target.equalsIgnoreCase(change.spelling)) return this;
            }
            return withCheckedSpelling(change);
        }

        boolean caseSuggestion() {
            return spellingSuggestion && hint != null && hint.changes.size() == 1
                && hint.changes.get(0).before.equalsIgnoreCase(hint.changes.get(0).spelling);
        }

        private Draft withCheckedSpelling(VoicePhraseHints.Change change) {
            if (change == null) return this;
            VoicePhraseHints.Suggestion proposal = new VoicePhraseHints.Suggestion(raw, List.of(change));
            if (!applyTerms(proposal.text, aliases).equals(proposal.text)
                    || !SpokenFormula.format(proposal.text).equals(proposal.text)
                    || format(proposal.text, aliases, tidy, normalizeNumbers, mixedSpacing).equals(formatted)) return this;
            return new Draft(raw, proposal, aliases, tidy, normalizeNumbers, mixedSpacing, null, false, false, true);
        }

        boolean canReviewMandarin() {
            return hint == null && !formatted.isEmpty() && canReviewFormula()
                && MandarinReview.eligible(raw) && SpokenFormula.format(raw).equals(raw);
        }

        Draft withMandarinReview(String spoken) {
            if (!canReviewMandarin()) return this;
            VoicePhraseHints.Suggestion suggestions = MandarinReview.suggest(raw, spoken);
            return suggestions == null ? this
                : new Draft(raw, suggestions, aliases, tidy, normalizeNumbers, mixedSpacing, null, false, true);
        }

        boolean canReviewMandarinContext() {
            return hint == null && !formatted.isEmpty() && canReviewFormula()
                && MandarinContext.isMandarin(raw) && SpokenFormula.format(raw).equals(raw);
        }

        Draft withMandarinContext(VoicePhraseHints.Change change) {
            if (change == null || !canReviewMandarinContext() || change.start < 0
                    || change.end != change.start + 1 || change.end > raw.length()
                    || change.spelling.length() != 1 || !raw.substring(change.start, change.end).equals(change.before)) return this;
            return new Draft(raw, new VoicePhraseHints.Suggestion(raw, List.of(change)), aliases, tidy, normalizeNumbers,
                mixedSpacing, null, false, true);
        }

        boolean reheardFormula() {
            return numberSuggestion || letterSuggestion;
        }

        List<VoicePhraseHints.Change> suggestions() {
            if (formulaSuggestion) return formulas;
            return hint == null ? Collections.emptyList() : hint.changes;
        }

        String withAcceptedTerms(BitSet selected) {
            if (selected.isEmpty()) return formatted;
            if (formulaSuggestion) {
                int index = selected.nextSetBit(0);
                if (index >= formulas.size() || formulas.size() > 1 && selected.cardinality() != 1) return formatted;
                VoicePhraseHints.Change choice = formulas.get(index);
                String base = reheardFormula() ? formatted : raw;
                String accepted = base.substring(0, choice.start) + choice.spelling + base.substring(choice.end);
                return reheardFormula() ? accepted : format(accepted, aliases, tidy, normalizeNumbers, mixedSpacing);
            }
            if (hint == null) return formatted;
            String accepted = hint.apply(raw, selected::get);
            if (personalSuggestion && !applyTerms(accepted, aliases).equals(accepted)) return formatted;
            return format(accepted, aliases, tidy, normalizeNumbers, mixedSpacing);
        }
    }
}
