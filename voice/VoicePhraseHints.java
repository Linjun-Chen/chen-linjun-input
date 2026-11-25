// SPDX-License-Identifier: MIT
package local.rime.voice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offers a narrow alternate transcript when the surrounding text supports a known phrase. */
final class VoicePhraseHints {
    private static final String INPUT = "输入法|键盘|词库|选词|用户词典|小狼毫|同文";
    private static final String SPEECH = "语音|识别|模型|录音|转写|麦克风";
    private static final String DRIVE = "google[ -]?drive";
    private static final String DRIVE_SPELLING_ERRORS = "gogle[ -]?drive|googl[ -]?drive";
    private static final String DRIVE_ERRORS = DRIVE_SPELLING_ERRORS + "|gle drive";
    private static final String REPO = "源码|代码|仓库|开源|提交|发布|构建|代码库|repo|repository";
    private static final String SENTENCE_END = "。！？!?；;\r\n";
    private static final Pattern KEYBOARD_WORKFLOW = Pattern.compile(INPUT + "|雾凇|Rime", Pattern.CASE_INSENSITIVE);
    private static final Pattern SNAPSHOT_ACTION = Pattern.compile("(?:同步|备份|导入|导出|交换)$");
    private static final Pattern DRIVE_SYNC = Pattern.compile("用[ \\t]*(?:" + DRIVE + "|"
        + DRIVE_SPELLING_ERRORS + "|谷歌(?:云盘|云端硬盘))[ \\t]*(?:来|自动)?[ \\t]*同步$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern DRIVE_FILE_ACTION = Pattern.compile("^[ \\t]*(?:(?:来|自动)[ \\t]*)?(?:同步|上传|备份|共享|下载)");
    private static final Pattern RIME_INPUT_METHOD = Pattern.compile("^[ \\t]*输入法");
    private static final Pattern RIME_DEPLOYMENT = Pattern.compile("输入法|词库[^，,]{0,14}(?:部署|重载)");
    private static final Pattern WEASEL_ACTION = Pattern.compile("^[ \\t]*(?:输入法|输入长句|(?:写完|导出|备份|同步)[^，,]{0,8}快照)");
    private static final Pattern REPOSITORY_CONTEXT = Pattern.compile(REPO + "|文档|安装说明", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERIPHERAL_CONTEXT = Pattern.compile("罗技|Logitech|鼠标|耳机|驱动|外设", Pattern.CASE_INSENSITIVE);
    private static final Pattern SOFTWARE_TRANSFER = Pattern.compile("安装包|安装文件|部署|快照");
    private static final Pattern SIGNAL_CONTEXT = Pattern.compile(
        "磁场|电磁|屏蔽|屏幕|仪器|传感器|显示器|信号|采样|相位|频谱|时钟|频率|赫兹|射频|电路|视频|图像");
    private static final Term[] TERMS = {
        new Term("Google Drive", latin(DRIVE) + "|谷歌[ ]?(?i:drive)(?![A-Za-z0-9_])",
            "云端|云盘|云硬盘|文件|备份|同步|上传|分享|cloud|upload|backup|sync"),
        new Term("drive.recognition", "Google Drive", latin(DRIVE_ERRORS),
            "云端|云盘|云硬盘|文件|备份|同步|上传|分享"),
        new Term("GitHub", latin("git[ -]?hub"), REPO),
        new Term("repo.recognition", "GitHub", latin("gi[ -]?hub|gitthub|g[ -]?hub"), REPO + "|安装说明"),
        new Term("rime.recognition", "Rime", latin("rime|rme"), INPUT + "|方案|雾凇|部署"),
        new Term("rime.homophone", "Rime", latin("rhyme"), null),
        new Term("SenseVoice", latin("sense[ -]?voice"), SPEECH),
        new Term("sensevoice.recognition", "SenseVoice", latin("sense[ -]?voiceice|sensense[ -]?voice"), SPEECH),
        new Term("ONNX", latin("onnx"), SPEECH + "|推理|运行时"),
        new Term("vosk.recognition", "Vosk", latin("vosk|fost"), null),
        new Term("context.window", "上下文窗口", "上下闻窗口|上下文窗囗", "大模型|窗口大小|长度|截断|token"),
        new Term("weasel.name", "小狼毫", "小狼嚎|小郎毫|小狼豪", INPUT + "|快照|输入长句"),
        new Term("frequency.homophones", "词频", "磁屏(?!蔽|幕)|词屏|词品", INPUT + "|同步[^。！？\n]{0,16}快照"),
        new Term("frequency.after-sync", "词频", "(?<=同步)(?:持屏|磁频)", INPUT + "|" + DRIVE + "|云端硬盘|快照"),
        new Term("frequency.missing-word", "词频", "(?<=同步)频(?=$|[。！？；，,.!?])",
            DRIVE + "|" + DRIVE_ERRORS + "|用户词典|词库|词频快照"),
    };

    private VoicePhraseHints() {}

    static Suggestion suggest(String recognized, String beforeCursor) {
        if (recognized.isEmpty()) return null;
        String context = lastSentence(beforeCursor);
        List<Change> changes = new ArrayList<>();
        for (Term term : TERMS) {
            Matcher match = term.variants.matcher(recognized);
            boolean alreadyUsed = term.canonical.matcher(context).find();
            while (match.find()) {
                if (match.group().equals(term.spelling)) continue;
                String local = sentenceNear(recognized, match.start(), match.end());
                if ("rime.homophone".equals(term.key)
                    && !(alreadyUsed && RIME_DEPLOYMENT.matcher(local).find())) continue;
                if ("repo.recognition".equals(term.key) && PERIPHERAL_CONTEXT.matcher(local).find()) continue;
                boolean certain = highConfidence(term, recognized, context, local, match, alreadyUsed);
                boolean supported = term.cues != null && (term.cues.matcher(context).find()
                    || term.cues.matcher(local).find());
                if (alreadyUsed || supported || certain) {
                    changes.add(new Change(match.start(), match.end(), match.group(), term, certain));
                }
            }
        }
        if (changes.isEmpty()) return null;
        changes.sort(Comparator.comparingInt(change -> change.start));
        StringBuilder alternative = new StringBuilder(recognized.length());
        StringBuilder safe = new StringBuilder(recognized.length());
        Change first = null;
        Change firstCorrection = null;
        Change firstUncertain = null;
        int corrections = 0;
        int uncertain = 0;
        int edits = 0;
        int at = 0;
        int safeAt = 0;
        for (Change change : changes) {
            if (change.start < at) continue;
            if (first == null) first = change;
            boolean spelling = change.spellingOnly();
            if (!spelling) {
                if (firstCorrection == null) firstCorrection = change;
                corrections++;
            }
            if (change.certain || spelling) {
                safe.append(recognized, safeAt, change.start).append(change.spelling);
                safeAt = change.end;
            } else {
                if (firstUncertain == null) firstUncertain = change;
                uncertain++;
            }
            alternative.append(recognized, at, change.start).append(change.spelling);
            at = change.end;
            edits++;
        }
        Change example = firstUncertain != null ? firstUncertain : firstCorrection != null ? firstCorrection : first;
        String safeText = corrections > uncertain ? safe.append(recognized, safeAt, recognized.length()).toString() : null;
        return new Suggestion(alternative.append(recognized, at, recognized.length()).toString(), edits,
            corrections == 0, example.before + " → " + example.spelling,
            corrections == 1 ? firstCorrection.key : null, safeText, uncertain == 1 ? firstUncertain.key : null);
    }

    private static boolean highConfidence(Term term, String text, String context, String local,
            Matcher match, boolean alreadyUsed) {
        if (term.spelling.equals("词频")) return isKeyboardFrequency(text, context, local, match);
        if (term.key == null) return false;
        int end = match.end();
        String right = text.substring(end, Math.min(text.length(), end + 24));
        switch (term.key) {
            case "drive.recognition":
                return !match.group().equalsIgnoreCase("gle drive") && DRIVE_FILE_ACTION.matcher(right).find();
            case "repo.recognition":
                return match.group().equalsIgnoreCase("gitthub") && REPOSITORY_CONTEXT.matcher(local).find();
            case "rime.recognition":
                return match.group().equalsIgnoreCase("rme")
                    && (RIME_INPUT_METHOD.matcher(right).find() || (alreadyUsed && RIME_DEPLOYMENT.matcher(local).find()));
            case "sensevoice.recognition":
            case "context.window":
                return term.cues.matcher(local).find();
            case "weasel.name":
                return WEASEL_ACTION.matcher(right).find();
            default:
                return false;
        }
    }

    private static boolean isKeyboardFrequency(String text, String context, String local, Matcher match) {
        if (SIGNAL_CONTEXT.matcher(local).find() || SIGNAL_CONTEXT.matcher(context).find()) return false;
        String left = text.substring(Math.max(0, match.start() - 32), match.start());
        boolean isSnapshot = text.startsWith("快照", match.end()) && SNAPSHOT_ACTION.matcher(left).find();
        if (isSnapshot && (KEYBOARD_WORKFLOW.matcher(local).find() || local.contains("手机"))) return true;
        if (match.group().equals("频")) return DRIVE_SYNC.matcher(left).find();
        return SNAPSHOT_ACTION.matcher(left).find() && KEYBOARD_WORKFLOW.matcher(context).find()
            && SOFTWARE_TRANSFER.matcher(local).find();
    }

    private static String lastSentence(String prefix) {
        int end = prefix.length();
        while (end > 0 && (Character.isWhitespace(prefix.charAt(end - 1)) || sentenceEnd(prefix.charAt(end - 1)))) end--;
        return sentenceNear(prefix.substring(0, end), end, end);
    }

    private static String sentenceNear(String text, int start, int end) {
        int lower = Math.max(0, start - 32);
        int upper = Math.min(text.length(), end + 32);
        while (start > lower && !sentenceEnd(text.charAt(start - 1))) start--;
        while (end < upper && !sentenceEnd(text.charAt(end))) end++;
        return text.substring(start, end);
    }

    private static boolean sentenceEnd(char character) {
        return SENTENCE_END.indexOf(character) >= 0;
    }

    private static String latin(String letters) {
        return "(?<![A-Za-z0-9_@./\\\\-])(?i:" + letters + ")(?![A-Za-z0-9_@/\\\\-]|\\.[A-Za-z0-9])";
    }

    private static final class Term {
        final String key;
        final String spelling;
        final Pattern canonical;
        final Pattern variants;
        final Pattern cues;

        Term(String spelling, String variants, String cues) {
            this(null, spelling, variants, cues);
        }

        Term(String key, String spelling, String variants, String cues) {
            this.key = key;
            this.spelling = spelling;
            canonical = Pattern.compile(spelling.charAt(0) < 128 ? latin(Pattern.quote(spelling)) : Pattern.quote(spelling));
            this.variants = Pattern.compile(variants);
            this.cues = cues == null ? null : Pattern.compile(cues, Pattern.CASE_INSENSITIVE);
        }
    }

    static final class Suggestion {
        final String text;
        final int edits;
        final boolean spellingOnly;
        final String example;
        final String key;
        final String safeText;
        final String remainingRule;

        Suggestion(String text, int edits, boolean spellingOnly, String example, String key,
                String safeText, String remainingRule) {
            this.text = text;
            this.edits = edits;
            this.spellingOnly = spellingOnly;
            this.example = example;
            this.key = key;
            this.safeText = safeText;
            this.remainingRule = remainingRule;
        }
    }

    private static final class Change {
        final int start;
        final int end;
        final String before;
        final String spelling;
        final String key;
        final boolean certain;

        Change(int start, int end, String before, Term term, boolean certain) {
            this.start = start;
            this.end = end;
            this.before = before;
            this.spelling = term.spelling;
            this.key = term.key;
            this.certain = certain;
        }

        boolean spellingOnly() {
            return stripSpellingSeparators(before).equalsIgnoreCase(stripSpellingSeparators(spelling));
        }

        private static String stripSpellingSeparators(String text) {
            return text.replace(" ", "");
        }
    }
}
