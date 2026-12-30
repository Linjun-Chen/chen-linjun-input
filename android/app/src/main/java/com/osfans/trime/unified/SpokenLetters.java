// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Join a dictated spelling, never arbitrary spaces between words. Runs before hint offsets are computed. */
final class SpokenLetters {
    private SpokenLetters() {}

    private static final String SPACE = "[\\p{Zs}\\t]";
    private static final Pattern RUN = sequence(SPACE + "++");
    // Some recognizers return AP I or GP U instead of three separate letters.
    // A multi-letter chunk must be all caps and unambiguous (or explicitly spelled).
    private static final Pattern BLOCKS = Pattern.compile(
        "(?<![a-zA-Z0-9_])[A-Z]{1,12}+(?:" + SPACE + "++[A-Z]{1,12}+(?![a-zA-Z0-9_])){1,11}+");
    private static final Pattern ENUMERATION = sequence(SPACE + "*+[，,、]" + SPACE + "*+");
    private static final Pattern MIXED = sequence("(?:" + SPACE + "*+[，,、]" + SPACE + "*+|" + SPACE + "++)");
    private static final String GAP = SPACE + "*+";
    // Only join explicitly present letters, digits and separators. In particular,
    // never infer a hyphen from a pause or turn a spoken number into a digit.
    private static final String DASH = GAP + "[-‑－]" + GAP;
    private static final Pattern MODEL = Pattern.compile(
        "(?i)(?<![a-z0-9_])(?:"
        + "u" + GAP + "s" + GAP + "b" + DASH + "c"
        + "|w" + GAP + "i" + DASH + "f" + GAP + "i"
        + "|(?:chat" + GAP + ")?g" + GAP + "p" + GAP + "t(?:" + DASH + "|" + SPACE + "++)"
        + "[0-9](?:" + GAP + "(?:o|\\." + GAP + "[0-9]{1,2}))?"
        + "|[rg]" + GAP + "t" + GAP + "x" + GAP + "[1-5](?:" + GAP + "[0-9]){3}"
        + "|d" + GAP + "d" + GAP + "r" + GAP + "[3-5]"
        + "|k" + GAP + "[0-9]" + GAP + "[0-9]" + SPACE + "++pro"
        + ")(?![a-z0-9_])");
    private static Pattern sequence(String between) {
        return Pattern.compile("(?<![a-zA-Z0-9_])[a-zA-Z](?:(?:" + between + ")[a-zA-Z](?![a-zA-Z0-9_]))++");
    }
    private static final Pattern JOIN = Pattern.compile("[\\p{Zs}\\t，,、]++");
    private static final Pattern EXPLICIT = Pattern.compile(
        "(?:拼写|拼成|拼作|拼的是|拼一下|英文单词|单词是|缩写|简称|(?i:\\bspell(?:ed|ing)?(?:[\\p{Zs}\\t]+(?:it|as|at|is))?))"
        + "[为是成作叫\\p{Zs}\\t:：，,]{0,8}$");
    private static final Pattern PROTECTED = Pattern.compile(
        "字母表|分别|选项|选出|选择题|备选|字母之间|保留空格|加空格|用空格|隔开|不要合并|逐个列|"
        + "变量|坐标|向量|方程|三角形|公式|矩阵|多项式|验证码|密码|车牌|序列号|"
        + "(?i:\\b(?:alphabet|options?|variables?|password|passcode|separate letters|keep spaces)\\b)");
    private static final Set<String> AMBIGUOUS = Set.of("abc", "abcd", "abcde", "xyz", "xyzabc", "xy", "iam");
    private static final Set<String> ABBREVIATIONS = Set.of(
        "ai","ui","ux","id","ip","pc","vr","ar","qr","tv","it","ok","os","io","hd","ad","pr","cd","sd",
        "gpt","api","cpu","gpu","usb","pdf","app","ios","css","html","sql","http","https","vpn","ram","rom",
        "llm","sdk","ide","apk","adb","url","dns","ocr","asr","tts","ssd","nfc","sim","gps","mac","ppt",
        "csv","json","xml","png","jpeg","jpg","gif","dll","exe","txt","zip","gdp","ibm","bbc","nba",
        "tcp","udp","uiux","aws","ssh","cmd","hdmi","wifi","imei","aigc","npu",
        "nas","amd","ceo","cto","cfo","pptx","docx","xlsx","psd","eps","jpegxl","heic",
        "xmlrpc","cdn","tls","ssl","jwt","rpc","cli","gui","uid","uuid","sso","lan",
        "wan","lte","oled","lcd","led","pcie","hdd","ddr","vram","bios","ups","diy","bpm","kpi");
    private static final Map<String, String> NAMES = Map.ofEntries(
        Map.entry("chatgpt","ChatGPT"), Map.entry("openai","OpenAI"), Map.entry("google","Google"),
        Map.entry("googledrive","Google Drive"), Map.entry("github","GitHub"), Map.entry("gmail","Gmail"),
        Map.entry("deepseek","DeepSeek"), Map.entry("android","Android"), Map.entry("iphone","iPhone"),
        Map.entry("ipad","iPad"), Map.entry("ios","iOS"), Map.entry("macos","macOS"), Map.entry("wifi","WiFi"),
        Map.entry("windows","Windows"), Map.entry("microsoft","Microsoft"), Map.entry("xiaomi","Xiaomi"),
        Map.entry("redmi","Redmi"), Map.entry("codex","Codex"), Map.entry("youtube","YouTube"),
        Map.entry("rime","Rime"), Map.entry("python","Python"), Map.entry("java","Java"), Map.entry("typeless","Typeless"));
    private static final Pattern BRAND_PREFIX = Pattern.compile("(?i)(?<![a-z0-9_@./-])(chat|open)[\\p{Zs}\\t]+$");
    private static final Pattern ARTICLE = Pattern.compile("(?i)[a-z]{2,}[\\p{Zs}\\t]+$");

    private static final Pattern IGNORE_CASE = Pattern.compile("不分大小写|忽略大小写|不区分大小写|无论大小写|大小写不限");
    private static final Pattern LITERAL_CASE = Pattern.compile(
        "大写|小写|原样|区分大小写|(?i:\\b(?:lower[ -]?case|upper[ -]?case|all caps|case[ -]?sensitive|as is)\\b)");

    // Unambiguous technical abbreviations only. In particular "it", "us", "ram",
    // "mac", "led", "app", "id" and "zip" can be ordinary English words.
    private static final Set<String> COMPACT_TECH = Set.of(
        "api","asr","cpu","gpu","npu","gpt","llm","sdk","apk","usb","pdf","html",
        "css","sql","tcp","udp","http","https","vpn","dns","ocr","tts","hdmi",
        "ssd","hdd","nfc","gps","json","xml","csv","jpeg","png","pptx","docx",
        "xlsx","heic","ssh","cdn","tls","jwt","rpc","uuid","vram","oled","kpi");
    private static final Set<String> COMPACT_NAMES = Set.of(
        "chatgpt","openai","github","gmail","deepseek","iphone","ipad","macos","ios",
        "youtube","microsoft","xiaomi","redmi");
    private static final Pattern COMPACT = Pattern.compile("[a-zA-Z]++");
    // A request to preserve spaces can come after the spelling, including
    // beyond the normal context window. Do not run even the case-only pass.
    private static final Pattern KEEP_TEXT = Pattern.compile(
        "原样|照抄|照写|分开写|分开输入|保留(?:所有|这些|中间的?|每个|全部)?空格|"
        + "保留间隔|用空格|隔开|不要合并|别合并|逐个列|原封不动|"
        + "用户名|用户名称|账号名?|帐号名?|口令|密钥|邀请码|验证码|密码|序列号|"
        + "(?i:\\b(?:as[ -]is|verbatim|literal(?:ly)?|do not join|don['’]t join|"
        + "(?:leave|keep|preserve|with|include)(?: the| all| original| these)? spac(?:es?|ing)|"
        + "space separated|separate letters|user[ -]?name|password|passcode|secret key|"
        + "one[ -]time code|verification code|serial number)\\b)");
    // Do not join the prefix of a second fragment attached to an identifier,
    // an address or an expression (for example, "A P id.txt" or "F O bar = 2").
    private static final Pattern STRUCTURED_TAIL = Pattern.compile(
        SPACE + "++[A-Za-z]{2,32}+(?:\\.[A-Za-z0-9]|" + SPACE + "*+[@_/\\\\=+<>×÷^*&#%\\-])");
    private static final Pattern EXACT_TEXT = Pattern.compile(
        "账号|用户名|邀请码|口令|密钥|文件名|域名|路径|网址|代码|邮箱|邮件地址|保持大小写|大小写敏感|"
        + "(?i:\\b(?:username|literal|filename|path|domain|email|code|verbatim|secret|token|identifier)\\b)");

    static boolean mayReview(String raw) {
        return !PROTECTED.matcher(raw).find() && !EXACT_TEXT.matcher(raw).find()
            && !KEEP_TEXT.matcher(raw).find()
            && !LITERAL_CASE.matcher(raw).find() && !DictationEditor.preserveOriginal(raw)
            && !raw.matches("(?s).*[0-9_@/\\\\=+#<>].*");
    }

    static boolean explicitReview(String prefix) {
        return EXPLICIT.matcher(prefix).find();
    }

    static boolean knownReviewName(String key) {
        return known(key) || SpokenNames.exact(key) != null || SpokenForms.distinct(key) != null;
    }

    static String join(String raw) {
        return join(raw, "");
    }

    static String join(String raw, String terms) {
        if (raw == null || raw.length() < 3 || DictationEditor.preserveOriginal(raw)
                || KEEP_TEXT.matcher(raw).find()) return raw;
        String joined = mayBeSpelled(raw) ? joinRuns(raw, terms) : raw;
        String cased = caseOnly(joined);
        // A spelled first half + an unspaced suffix can become two known
        // uppercase chunks here. Resolve those exact names in one stable pass.
        if (!joined.equals(raw) && cased.contains(" ")) {
            cased = join(cased, BLOCKS, false, terms);
        }
        if (cased == joined || terms == null || terms.isEmpty()) return cased;
        // A personal alias owns its spelling, including an all-lowercase one.
        try {
            return DictationEditor.termMatches(joined, terms).isEmpty()
                && DictationEditor.termMatches(cased, terms).isEmpty() ? cased : joined;
        } catch (IllegalArgumentException badRule) {
            return joined;
        }
    }

    private static boolean edge(String text, int pos, boolean right) {
        if (pos == 0 && !right || pos == text.length() && right) return true;
        int c = right ? text.codePointAt(pos) : text.codePointBefore(pos);
        // Keep Unicode identifiers, shell fragments, filenames and network addresses intact.
        if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN || Character.isWhitespace(c)
                || Character.isSpaceChar(c) || "，。、！？；（）【】,!?;()".indexOf(c) >= 0) return true;
        return right && c == '.' && (pos + 1 == text.length() ||
                Character.isWhitespace(text.charAt(pos + 1)) || Character.isSpaceChar(text.charAt(pos + 1)));
    }

    private static String caseOnly(String text) {
        Matcher m = COMPACT.matcher(text);
        StringBuilder out = null;
        int copied = 0;
        while (m.find()) {
            int start = m.start(), end = m.end();
            if (end - start < 3 || end - start > 9 || !edge(text, start, false)
                    || !edge(text, end, true)) continue;
            String token = m.group();
            String key = token.toLowerCase(Locale.ROOT);
            if (!COMPACT_TECH.contains(key) && !COMPACT_NAMES.contains(key)) continue;
            // Don't correct personal casing, or expand/insert/delete any characters.
            if (!token.regionMatches(1, key, 1, key.length() - 1) || unsafeBoundary(text, start, end)) continue;
            String value = COMPACT_NAMES.contains(key) ? NAMES.get(key) : key.toUpperCase(Locale.ROOT);
            if (value == null || !token.equalsIgnoreCase(value) || value.equals(token)) continue;
            if (out == null) {
                if (LITERAL_CASE.matcher(text).find() || PROTECTED.matcher(text).find()
                        || EXACT_TEXT.matcher(text).find()) return text;
                out = new StringBuilder(text.length());
            }
            out.append(text, copied, start).append(value);
            copied = end;
        }
        return out == null ? text : out.append(text, copied, text.length()).toString();
    }

    private static String joinRuns(String raw, String terms) {
        if (!PROTECTED.matcher(raw).find() && !LITERAL_CASE.matcher(raw).find()
                && !EXACT_TEXT.matcher(raw).find()) {
            String formatted = joinModels(raw);
            if (formatted.indexOf(',') >= 0 || formatted.indexOf('，') >= 0 || formatted.indexOf('、') >= 0) {
                // A pause may be transcribed as a comma in just one gap of a spelling.
                formatted = join(formatted, MIXED, true, terms);
            }
            if (!formatted.equals(raw)) {
                try {
                    if (terms != null && !terms.isEmpty() && (!DictationEditor.termMatches(raw, terms).isEmpty()
                            || !DictationEditor.termMatches(formatted, terms).isEmpty())) return raw;
                } catch (IllegalArgumentException badRule) {
                    return raw;
                }
                raw = formatted;
            }
        }
        // A comma can separate two different spellings. Resolve spaces first, and
        // only join comma lists when the result is known or spelling is requested.
        String blocks = join(raw, BLOCKS, false, terms);
        String spaced = join(blocks, RUN, false, terms);
        return join(spaced, ENUMERATION, true, terms);
    }

    private static String joinModels(String raw) {
        Matcher match = MODEL.matcher(raw);
        StringBuilder out = null;
        int copied = 0;
        while (match.find()) {
            int start = match.start(), end = match.end();
            if (end - start > 64 || !edge(raw, start, false) || !edge(raw, end, true)
                    || unsafeBoundary(raw, start, end) || VoiceFixes.protectedAt(raw, start, end)) continue;
            String token = match.group();
            String key = JOIN.matcher(token).replaceAll("").toUpperCase(Locale.ROOT);
            if (key.length() == token.length()) continue;
            int next = end;
            while (next < raw.length() && space(raw.charAt(next))) next++;
            if (next < raw.length() && Character.isDigit(raw.charAt(next)) && !key.startsWith("WI")) continue;
            String value;
            if (key.startsWith("USB")) value = "USB-C";
            else if (key.startsWith("WI")) value = "Wi-Fi";
            else if (key.startsWith("DDR")) value = key;
            else if (key.startsWith("K")) value = key.substring(0, 3) + " Pro";
            else if (key.startsWith("RTX") || key.startsWith("GTX")) value = key.substring(0, 3) + " " + key.substring(3);
            else {
                int at = key.indexOf("GPT") + 3;
                boolean dash = !Character.isDigit(key.charAt(at));
                value = (at == 3 ? "GPT" : "ChatGPT") + (dash ? "-" : " ")
                    + key.substring(at + (dash ? 1 : 0)).toLowerCase(Locale.ROOT);
            }
            if (value.equals(token)) continue;
            if (out == null) out = new StringBuilder(raw.length());
            out.append(raw, copied, start).append(value);
            copied = end;
        }
        return out == null ? raw : out.append(raw, copied, raw.length()).toString();
    }

    private static boolean mayBeSpelled(String raw) {
        for (int i = 1; i + 1 < raw.length(); i++) {
            char separator = raw.charAt(i);
            if (space(separator) && Character.isDigit(raw.charAt(i - 1))) return true;
            if ((space(separator) || separator == ',' || separator == '，' || separator == '、')
                    && ((raw.charAt(i - 1) >= 'A' && raw.charAt(i - 1) <= 'Z')
                        || (raw.charAt(i - 1) >= 'a' && raw.charAt(i - 1) <= 'z'))) return true;
        }
        return false;
    }

    private static String join(String raw, Pattern run, boolean comma, String terms) {
        Matcher m = run.matcher(raw);
        StringBuilder result = null;
        int last = 0;
        while (m.find()) {
            int start = m.start(), end = m.end();
            if (end - start > 128 || unsafeBoundary(raw, start, end)
                    || STRUCTURED_TAIL.matcher(raw).region(end, raw.length()).lookingAt()) continue;
            String letters = JOIN.matcher(m.group()).replaceAll("");
            if (letters.length() > 32) continue;
            String key = letters.toLowerCase(Locale.ROOT);
            if (run == MIXED && (!known(key) || letters.length() < 3 || RUN.matcher(m.group()).matches()
                    || ENUMERATION.matcher(m.group()).matches() || !edge(raw, start, false)
                    || !edge(raw, end, true) || VoiceFixes.protectedAt(raw, start, end))) continue;
            String before = raw.substring(Math.max(0, start - 40), start);
            String after = raw.substring(end, Math.min(raw.length(), end + 24));
            boolean explicit = EXPLICIT.matcher(before).find();
            if (PROTECTED.matcher(before + " " + after).find()) continue;
            if (run == BLOCKS) {
                String[] parts = JOIN.split(m.group());
                if (parts.length == letters.length()) continue; // handled below as individual letters
                if (!known(key) && !(explicit && (parts[0].length() == 1 || parts[parts.length - 1].length() == 1))) continue;
            }
            if (!explicit && letters.length() == 2 && letters.charAt(0) == 'a'
                    && ARTICLE.matcher(before).find() && !key.equals("ai")) continue;
            if (!explicit && !comma && !known(key) && letters.length() > 2 && !SpellingCase.wordPrompt(before) &&
                    (letters.charAt(0) == 'a' || letters.charAt(0) == 'I' || letters.charAt(0) == 'A')) {
                // "I need a U S B cable" must not turn into "I need aUSB cable".
                if (known(key.substring(1)) || letters.charAt(0) == 'a' && ARTICLE.matcher(before).find()) {
                    do { start++; } while (space(raw.charAt(start)));
                    letters = letters.substring(1);
                    key = key.substring(1);
                    before = "";
                }
            }
            if (!known(key) && !explicit && (letters.length() < 3 || AMBIGUOUS.contains(key) || comma)) continue;
            if (key.equals("iam") || (letters.equals("It") && !explicit)) continue;
            String context = before + " " + after;
            boolean literal = LITERAL_CASE.matcher(context).find()
                && LITERAL_CASE.matcher(IGNORE_CASE.matcher(context).replaceAll("")).find();
            String word = literal ? letters : NAMES.get(key);
            if (word == null && ABBREVIATIONS.contains(key)) {
                word = key.toUpperCase(Locale.ROOT);
                if (run == RUN && raw.length() <= 192 && letters.equals(word) && SpokenLetters.mayReview(raw)
                        && !SpellingCase.acronym(raw) && (terms == null || terms.isEmpty())) {
                    String spelling = SpokenNames.exact(key);
                    if (spelling != null && spelling.matches("[A-Z]{2,}[a-z]")) word = spelling;
                }
            }
            // Do not broaden known(): that would create new joins across word or comma boundaries.
            // This lookup is limited to runs we already join, with no changes to the letters.
            if (word == null && run == RUN && key.length() >= 4
                    && letters.equals(key.toUpperCase(Locale.ROOT))
                    && !LITERAL_CASE.matcher(before + " " + after).find()) {
                word = SpellingCase.name(raw, terms, key, SpokenNames.exact(key));
            }
            if (word == null) word = letters;
            Matcher brand = BRAND_PREFIX.matcher(before);
            if (!literal && brand.find()) {
                String name = NAMES.get(brand.group(1).toLowerCase(Locale.ROOT) + key);
                int at = start - before.length() + brand.start();
                if (name != null && at >= last) {
                    start = at;
                    word = name;
                }
            }
            if (result == null) result = new StringBuilder(raw.length());
            result.append(raw, last, start).append(word);
            last = end;
        }
        return result == null ? raw : result.append(raw, last, raw.length()).toString();
    }

    private static boolean known(String key) {
        return ABBREVIATIONS.contains(key) || NAMES.containsKey(key);
    }

    static boolean fragmentBoundary(String raw, int start, int end) {
        return edge(raw, start, false) && edge(raw, end, true) && !unsafeBoundary(raw, start, end);
    }

    private static boolean unsafeBoundary(String raw, int start, int end) {
        int left = start, right = end;
        while (left > 0 && space(raw.charAt(left - 1))) left--;
        while (right < raw.length() && space(raw.charAt(right))) right++;
        if (left > 0 && "@./\\_+=<>×÷^*/:&#%-$".indexOf(raw.charAt(left - 1)) >= 0 &&
            !(raw.charAt(left - 1)==':' && EXPLICIT.matcher(raw.substring(Math.max(0,start-40),start)).find())) return true;
        if (right == raw.length()) return false;
        char c = raw.charAt(right);
        if ("@/\\_+=<>×÷^*:&#%-$".indexOf(c) >= 0) return true;
        return c == '.' && right + 1 < raw.length() && Character.isLetterOrDigit(raw.charAt(right + 1));
    }

    private static boolean space(char c) {
        return c == '\t' || Character.isSpaceChar(c);
    }
}
