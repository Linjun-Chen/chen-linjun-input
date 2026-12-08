// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;

/** Runs the deterministic text suite on a desktop JDK without installing the APK. */
public final class DictationEditorTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        for (String line : Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] fields = line.split("\t", -1);
            String raw = literal(fields[1]);
            String expected = literal(fields[2]);
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
            same(fields[0] + " / " + raw, expected, draft.formatted);
            if (fields[0].startsWith("math")) {
                same("math raw draft", raw, draft.raw);
                same("math without formatting", raw, DictationEditor.draft(raw, null, "", false).formatted);
            }
        }
        formulaSuggestions();
        mandarinReview();
        letterScriptReview();
        coefficientAndBracketReview();
        algebraOperandReview();
        englishLetterNameReview();
        reheardAlgebra();
        reheardGroupedDivision();
        reheardCaseCues();
        reheardLetterIndex();
        formulaHeadings();
        formulaNotes();
        formulaNotesWithFollowingProse();
        joinedFormulaSuggestions();
        verbatimRequests();
        misheardOperators();
        fractionSpeechReview();
        compoundFormulaSuggestions();
        namedFormulaOperands();
        namedCalculationsWithConjunctions();
        measuredResultSuggestions();
        measuredResultReview();
        energyResultSuggestions();
        energyUnitReview();
        formulaBoundarySuggestions();
        formulaBoundaryNumberReview();
        compoundNumberReview();
        namedFractionPlaceValueReview();
        namedSumMultiplierReview();
        alternativeFormulaScopes();
        algebraFractionSuggestions();
        fractionVariableReview();
        repeatedTeenDenominatorReview();
        unclearFractionReview();
        interruptedMultiplication();
        spokenNumberReview();
        englishNumberReview();
        englishResultReview();
        englishShortEquality();
        englishPowerReview();
        englishOperandReview();
        malformedNumberReview();
        equalityChainReview();
        poweredMultiplicationReview();
        misnormalizedTensReview();
        String spoken = "今天先测试上下文窗口再用gle drive同步频。";
        DictationEditor.Draft terminology = DictationEditor.draft(spoken, VoicePhraseHints.suggest(spoken, ""), "", true);
        same("uncertain term remains a suggestion", spoken, terminology.formatted);
        same("both contextual errors", "今天先测试上下文窗口再用 Google Drive 同步词频。", acceptAll(terminology));
        same("one confirmation changes just that term", "今天先测试上下文窗口再用gle drive同步词频。",
            accept(terminology, 1));
        String repeated = "我们今天同步频。";
        VoicePhraseHints.Suggestion correction = VoicePhraseHints.suggest(repeated, "输入法词库已经备份。");
        DictationEditor.Draft first = DictationEditor.draft(repeated, correction, "", true);
        same("first visit needs confirmation", repeated, first.formatted);
        same("first confirmation", "我们今天同步词频。", accept(first, 0));
        DictationEditor.Draft next = DictationEditor.draft(repeated, correction, "", true);
        same("new utterance still asks for confirmation", repeated, next.formatted);
        same("suggestion preserves original", repeated, next.raw);
        String noContext = "我们现在同步频。";
        same("suggestion still requires its context", noContext, DictationEditor
            .draft(noContext, VoicePhraseHints.suggest(noContext, ""), "", true).formatted);
        String quoted = "原话是「我们用 Google Drive 同步频」。";
        same("keep quotations with all suggestions selected", quoted, acceptAll(DictationEditor
            .draft(quoted, VoicePhraseHints.suggest(quoted, "词库"), "", true)));
        String earlier = "这里讨论键盘。接下来要同步词频快照。";
        same("editor context", "我已经处理词频。", VoicePhraseHints.suggest("我已经处理磁屏。", earlier).text);
        same("no editor context", null, VoicePhraseHints.suggest("我已经处理磁屏。", ""));
        same("a driver is not Drive", null, VoicePhraseHints.suggest("我刚更新了gogle driver。", "云盘备份。"));
        String snapshot = "手机每天同步磁屏快照。";
        VoicePhraseHints.Suggestion snapshotHint = VoicePhraseHints.suggest(snapshot, "");
        DictationEditor.Draft snapshotDraft = DictationEditor.draft(snapshot, snapshotHint, "", true);
        same("high-confidence suggestion stays separate", snapshot, snapshotDraft.formatted);
        same("snapshot after explicit confirmation", "手机每天同步词频快照。", accept(snapshotDraft, 0));
        String spokenRevision = "嗯每天同步持平快照，我们周三阿不是周四见面。";
        DictationEditor.Draft recorded = DictationEditor.draft(spokenRevision,
            VoicePhraseHints.suggest(spokenRevision, ""), "", true);
        same("recorded transcript remains intact", spokenRevision, recorded.raw);
        same("format a spoken revision without punctuation", "每天同步持平快照，我们周四见面。", recorded.formatted);
        same("confirm the recorded snapshot suggestion", "每天同步词频快照，我们周四见面。", accept(recorded, 0));
        for (String misheard : new String[]{"磁平", "辞平"}) {
            String utterance = "每天同步" + misheard + "快照。";
            DictationEditor.Draft newSnapshot = DictationEditor.draft(utterance,
                VoicePhraseHints.suggest(utterance, ""), "", true);
            same("leave the snapshot term in the raw wording", utterance, newSnapshot.formatted);
            same("apply the snapshot term after confirmation", "每天同步词频快照。", accept(newSnapshot, 0));
        }
        same("do not offer a snapshot term for signal analysis", null,
            VoicePhraseHints.suggest("同步磁平快照时已经开始采样。", ""));
        same("keep a financial description", null, VoicePhraseHints.suggest("销售额持平，已同步本周快照。", "词频"));
        same("bare negation is not a spoken revision", "会议在周三不是周四。", DictationEditor
            .draft("会议在周三不是周四。", null, "", true).formatted);
        same("keep what the recognizer heard", snapshot, snapshotDraft.raw);
        same("automatic correction follows the polish preference", snapshot,
            DictationEditor.draft(snapshot, snapshotHint, "", false).formatted);
        same("optional suggestion when formatting is off", "手机每天同步词频快照。",
            accept(DictationEditor.draft(snapshot, snapshotHint, "", false), 0));
        String driveSync = "键盘用Google Drive同步频。";
        same("formatting preserves the inferred terminology", "键盘用 Google Drive 同步频。",
            DictationEditor.draft(driveSync, VoicePhraseHints.suggest(driveSync, ""), "", true).formatted);
        for (String held : new String[] {
            "手机每天同步磁屏快照，查看磁场。",
            "磁屏快照在手机里。",
            "手机拍摄磁屏快照。",
            "记录电路的同步频。",
            "手机每天同步磁屏幕后面的视频。",
            "他照读了「手机每天同步磁屏快照」。",
        }) {
            same("avoid over-correcting context", held,
                DictationEditor.draft(held, VoicePhraseHints.suggest(held, "词频"), "", true).formatted);
        }
        same("keep signal context from the editor", snapshot,
            acceptAll(DictationEditor.draft(snapshot, VoicePhraseHints.suggest(snapshot, "目前在测量磁场。"), "", true)));
        same("no term suggestion during signal measurement", null,
            VoicePhraseHints.suggest("刚才记录电路的同步频。", "正在查看键盘词频设置。"));
        String mixedConfidence = snapshot + "安装说明放到GHub。";
        DictationEditor.Draft mixed = DictationEditor.draft(mixedConfidence,
            VoicePhraseHints.suggest(mixedConfidence, ""), "", true);
        same("both changes await review", mixedConfidence, mixed.formatted);
        same("confirm the second term independently", "手机每天同步磁屏快照。安装说明放到 GitHub。", accept(mixed, 1));
        same("both spellings after two confirmations", "手机每天同步词频快照。安装说明放到 GitHub。", acceptAll(mixed));
        same("cloud file action with two clear recognition errors",
            "今天先检查上下文窗口，再用 Google Drive 同步词频。",
            confirmed("今天先检查上下文窗口，再用gogle drive同步频。", ""));
        same("Rime before input method", "我们现在配置 Rime 输入法。",
            confirmed("我们现在配置rme输入法。", ""));
        same("keyboard term after update context", "本次更新只同步词频，不用复制安装文件。",
            confirmed("本次更新只同步磁频，不用复制安装文件。", "请先备份词库。"));
        same("tool name linked to a snapshot", "等小狼豪豪写完快照。等小狼毫写完快照再退出。",
            confirmed("等小狼豪豪写完快照。等小狼嚎写完快照再退出。", ""));
        same("GitHub with a repository action", "请把文档更新到 GitHub。",
            confirmed("请把文档更新到gitthub。", ""));
        same("SenseVoice named in a model discussion", "试一下 SenseVoice 的离线识别。",
            confirmed("试一下sensense voice的离线识别。", ""));
        same("a peripheral utility keeps its name", null,
            VoicePhraseHints.suggest("按安装说明配置罗技鼠标的GHub。", "在 GitHub 下载过源码。"));
        same("rhyming in a different context keeps its meaning", null,
            VoicePhraseHints.suggest("这个英文单词的rhyme叫什么？", "Rime 输入法已经配置好了。"));
        String rhymeDeployment = "更新Rhyme的词库后重新部署。";
        VoicePhraseHints.Suggestion rhymeHint = VoicePhraseHints.suggest(rhymeDeployment, "在这个 Rime 方案里操作。");
        DictationEditor.Draft rhyme = DictationEditor.draft(rhymeDeployment, rhymeHint, "", true);
        same("homophone stays unchanged when formatting", rhymeDeployment, rhyme.formatted);
        same("an ambiguous product name is offered separately", "更新 Rime 的词库后重新部署。", accept(rhyme, 0));
        same("a drive acronym without the file context is optional", "去看下gogle drive的文件。",
            DictationEditor.draft("去看下gogle drive的文件。", VoicePhraseHints.suggest("去看下gogle drive的文件。", ""), "", true).formatted);
        same("the complete term from an audio workflow stays put", "请用 Google Drive 同步频谱。",
            confirmed("请用google drive同步频谱。", "词频同步已经配置好了。"));
        same("a quoted term remains as spoken", "原话是「用gogle drive同步频」。",
            confirmed("原话是「用gogle drive同步频」。", ""));
        same("unknown terms preserved", "请和袁梓淇确认。", DictationEditor.draft("请和袁梓淇确认。", null, "", true).formatted);
        same("personal term", "请让魏子琪和顾工来一下。",
            DictationEditor.draft("请让卫子琪和顾工来一下。", null, "卫子琪=魏子琪\n卫子=另一位", true).formatted);
        same("no cascade", "魏子琪和安悦。",
            DictationEditor.draft("卫子琪和安悦。", null, "卫子琪=魏子琪\n魏子琪=郑梓琪", true).formatted);
        same("personal alias literal punctuation", "请带 $PD 过来。",
            DictationEditor.draft("请带 alpha 过来。", null, "alpha=$PD", true).formatted);
        same("personal alias does not match a domain", "到alpha.dev查看。",
            DictationEditor.draft("到alpha.dev查看。", null, "alpha=Alpha", true).formatted);
        String alias = "power point=PowerPoint";
        same("personal alias tolerates case and word spacing", "请把 PowerPoint 发给我。",
            DictationEditor.draft("请把 Power   POINT 发给我。", null, alias, true).formatted);
        same("personal alias counts credit the saved spelling", "{power point=2}",
            DictationEditor.termMatches("Power   POINT and power point", alias).toString());
        same("longest matching personal alias wins", "找 RepoIssue。",
            DictationEditor.draft("找 REPO   ISSUE。", null, "repo=仓库\nrepo issue=RepoIssue", true).formatted);
        String ambiguous = "pilot=甲\nPILOT=乙";
        same("conflicting aliases keep their exact matches", "甲、乙和Pilot。",
            DictationEditor.draft("pilot、PILOT和Pilot。", null, ambiguous, true).formatted);
        String protectedTerms = "账号ALPHA+alerts@example.com，代码alpha_name，留着alpha's字样。";
        same("personal aliases preserve email addresses, identifiers and contractions", protectedTerms,
            DictationEditor.draft(protectedTerms, null, "alpha=Alpha", true).formatted);
        same("personal aliases preserve URL paths and query values", "到https://beta.test/ALPHA?tag=ALPHA&next=x查看。",
            DictationEditor.draft("到https://beta.test/ALPHA?tag=ALPHA&next=x查看。", null, "alpha=Alpha", true).formatted);
        same("original after local edits", "嗯，找一下卫子琪。",
            DictationEditor.draft("嗯，找一下卫子琪。", null, "卫子琪=魏子琪", true).raw);
        same("polish disabled", "呃，预算是3000元，不对，是3500元。",
            DictationEditor.draft("呃，预算是3000元，不对，是3500元。", null, "", false).formatted);
        String codeSwitch = "请用Python和Visual Studio检查don't的问题。";
        same("mixed speech spacing", "请用 Python 和 Visual Studio 检查 don't 的问题。",
            DictationEditor.draft(codeSwitch, null, "", true, false, true).formatted);
        same("mixed speech spacing disabled", codeSwitch,
            DictationEditor.draft(codeSwitch, null, "", true, false, false).formatted);
        same("original mixed speech remains available", codeSwitch,
            DictationEditor.draft(codeSwitch, null, "", true, false, true).raw);
        String technical = "用C++访问https://example.com/a?x=1，账号dev@example.com，接口USB-C和路径C:\\src\\App。";
        same("mixed spacing preserves technical tokens", technical,
            DictationEditor.draft(technical, null, "", true, false, true).formatted);
        invalid("无等号");
        invalid("旧写法=");
        invalid("同样的=同样的");
        invalid("旧写法=新写法\n旧写法=别的写法");
        invalid("a=乙");
        rangeChecks();
        if (args.length > 1) {
            try (var reader = Files.newBufferedReader(Path.of(args[1]), StandardCharsets.UTF_8)) {
                int audio = 0;
                for (VoiceRegression.Sample item : VoiceRegression.run(reader)) {
                    if (item.audio) audio++;
                    else same("voice-v1 case " + item.id, item.expected, item.result);
                }
                same("audio-only cases are never counted as text", "4", Integer.toString(audio));
            }
        }
        System.out.println("Passed " + checks + " dictation checks");
    }

    private static String literal(String text) {
        return text.replace("\\n", "\n").replace("\\x60", Character.toString(96));
    }

    private static void rangeChecks() {
        String before = "前缀🙂";
        String after = "后缀";
        int start = 120 + before.length();
        DictationRange original = DictationRange.read(before + after, 120, before.length(), before.length(), 96);
        same("UTF-16 absolute anchor", start, original.start());
        DictationRange written = original.afterReplacement("保留周一，不对，周二");
        int end = written.end() - 120;
        same("full original read-back", written,
            DictationRange.read(written.before() + after, 120, end, end, written.before().length()));
        same("a moved cursor invalidates the range", false, written.equals(
            DictationRange.read(written.before() + after, 120, end - 1, end - 1, written.before().length())));
        same("same-length text changes invalidate the range", false, written.equals(
            DictationRange.read(written.before().replace("周二", "周三") + after, 120, end, end, written.before().length())));
        same("changing the suffix invalidates the range", false, written.equals(
            DictationRange.read(written.before() + "新尾", 120, end, end, written.before().length())));
        same("a selected range invalidates the collapsed anchor", false, written.equals(
            DictationRange.read(written.before() + after, 120, end - 1, end, written.before().length())));
        same("unknown editor offset", null, DictationRange.read(before, -1, 0, 0, 96));
        same("selection across an emoji surrogate pair", null, DictationRange.read(before, 0, 3, 3, 96));
        same("out-of-range selection", null, DictationRange.read(before, 0, 6, 6, 96));
        same("oversized replacement", null, original.afterReplacement("字".repeat(DictationRange.MAX_TEXT + 1)));
        same("formatted draft preserves the original prefix", before + "保留周二", original.afterReplacement("保留周二").before());
        same("partial filtered write is not a verified replacement", false, original.afterReplacement("星期一").equals(
            DictationRange.read(before + "星期" + after, 120, before.length() + 2, before.length() + 2, 96)));
    }

    private static void formulaSuggestions() {
        String raw = "A subscript 1+ be subscript 2.";
        DictationEditor.Draft review = DictationEditor.draft(raw, null, "", true);
        same("typed formula review retains the source", raw, review.raw);
        same("formatting alone retains the homophone", raw, review.formatted);
        same("formula suggestion is marked separately from terms", true, review.formulaSuggestion);
        same("one localized correction", "be → b", review.suggestions().get(0).label());
        same("formula requires confirmation", raw, review.withAcceptedTerms(new BitSet()));
        same("confirm inference and render the complete formula", "A₁+b₂", accept(review, 0));
        same("restore the identical original", raw, review.raw);
        same("review is enabled when unrelated user aliases exist", true,
            DictationEditor.draft(raw, null, "foo=bar", true).formulaSuggestion);
        same("no inference for literal editors", false,
            DictationEditor.draft(raw, null, "", false).formulaSuggestion);
        same("confirm a mixed-language expression", "公式是 B₂+a₁",
            accept(DictationEditor.draft("公式是 Bee下标二加a下标一。", null, "", true), 0));
        same("confirm a lower-case mathematical variable", "x₁−b₁₂",
            accept(DictationEditor.draft("x subscript one minus bee subscript 12", null, "", true), 0));
        String grouped = "左括号一加2又括号的4次幂。";
        DictationEditor.Draft bracket = DictationEditor.draft(grouped, null, "", true);
        same("the grouped formula retains the original transcript", grouped, bracket.raw);
        same("formatting alone leaves the misheard bracket untouched", grouped, bracket.formatted);
        same("the bracket correction is labeled as a formula suggestion", true, bracket.formulaSuggestion);
        same("the suggestion identifies the word that changes", "又括号 → 右括号", bracket.suggestions().get(0).label());
        same("declining the bracket correction retains the transcript", grouped, bracket.withAcceptedTerms(new BitSet()));
        same("confirm the corrected closing bracket", "(1+2)⁴", accept(bracket, 0));
        same("confirm the corrected inner bracket", "(2×(3+4))²", accept(
            DictationEditor.draft("左括号二乘左括号三加四又括号右括号的平方", null, "", true), 0));
        same("confirm traditional bracket spellings", "公式是 (x+2)³", accept(
            DictationEditor.draft("公式是左括號x加二又括號的立方", null, "", true), 0));
        String paused = "左括号5减2又，括号的立方等于27。";
        DictationEditor.Draft pausedBracket = DictationEditor.draft(paused, null, "", true);
        same("a pause inside the misheard bracket keeps the raw draft", paused, pausedBracket.raw);
        same("formatting still requires confirmation for a misheard bracket", paused, pausedBracket.formatted);
        same("the review identifies the full bracket with its pause", "又，括号 → 右，括号",
            pausedBracket.suggestions().get(0).label());
        same("declining the paused bracket correction leaves the text intact", paused,
            pausedBracket.withAcceptedTerms(new BitSet()));
        same("applying the correction joins the bracket and the power", "(5−2)³=27", accept(pausedBracket, 0));
        same("a paused closing bracket works inside a root", "√(9+16)≥4", accept(
            DictationEditor.draft("根号左，括号9加16又，括号大于等于4。", null, "", true), 0));
        same("traditional brackets can contain spaces around the pause", "公式是 (x+2)³", accept(
            DictationEditor.draft("公式是左，括號x加二又 ， 括號的立方。", null, "", true), 0));
        String multiply = "四剩左，括号九减五又，括号等于十六。";
        DictationEditor.Draft product = DictationEditor.draft(multiply, null, "", true);
        same("grouped multiplication keeps the first draft", multiply, product.raw);
        same("declining both changes leaves the draft intact", multiply, product.withAcceptedTerms(new BitSet()));
        same("multiplication and bracket corrections use one review", 1, product.suggestions().size());
        same("apply both corrections", "4×(9−5)=16", accept(product, 0));
        same("restore the first draft after applying the suggestion", multiply, product.raw);
        same("correct only the multiplication when the bracket was recognized", "7×(2+6)>55", accept(
            DictationEditor.draft("七胜左括号二加六右括号大于五十五。", null, "", true), 0));
        same("correct traditional multiplication homophones", "7×(2+6)>55", accept(
            DictationEditor.draft("七勝左括號二加六又，括號大於五十五。", null, "", true), 0));
        String shortened = "20胜左括号15减1又，括号大于等于100。";
        DictationEditor.Draft missingTen = DictationEditor.draft(shortened, null, "", true);
        same("wait for the second reading when the model may have shortened ten", true, missingTen.canReviewNumbers());
        same("avoid a premature recommendation with an uncertain number", false, missingTen.formulaSuggestion);
        DictationEditor.Draft reheard = missingTen.withNumberReview("二十胜左括号十五减十右括号大于等于一百");
        same("show the corroborated correction for confirmation", true, reheard.numberSuggestion);
        same("keep the original when declining number review", shortened, reheard.withAcceptedTerms(new BitSet()));
        same("apply the second reading of ten", "20×(15−10)≥100", accept(reheard, 0));
        same("the second reading may recognize multiplication directly", "20×(15−10)≥100", accept(
            missingTen.withNumberReview("二十乘左括号十五减十右括号大于等于一百"), 0));
        same("a repeated one remains one", "20×(15−1)≥100", accept(
            missingTen.withNumberReview("二十乘左括号十五减一右括号大于等于一百"), 0));
        same("reject a number review that disagrees elsewhere", missingTen,
            missingTen.withNumberReview("二十乘左括号十六减十右括号大于等于一百"));
        same("second reading does not change a comparison operator", missingTen,
            missingTen.withNumberReview("二十乘左括号十五减十右括号小于一百"));
        String namedOperand = "二十乘一加七分之五的和等于七分之二百四十。";
        DictationEditor.Draft scope = DictationEditor.draft(namedOperand, null, "", true);
        same("the inferred grouping preserves the raw draft", namedOperand, scope.raw);
        same("format does not apply an inferred grouping", namedOperand, scope.formatted);
        same("grouping is offered as a formula", true, scope.formulaSuggestion);
        same("discarding the proposal retains the original", namedOperand, scope.withAcceptedTerms(new BitSet()));
        same("accept the proposed grouping without changing the numbers", "20×(1+5/7)=240/7", accept(scope, 0));
        same("the grouping does not require a second reading", false, scope.canReviewNumbers());
        same("plain dictation keeps the spoken calculation", false,
            DictationEditor.draft(namedOperand, null, "", false).formulaSuggestion);
        same("check a proposed divisor with exact fractions", "4/5÷((3/5)+1/2)=8/11", accept(
            DictationEditor.draft("五分之四除以五分之三加二分之一的和等于十一分之八。", null, "", true), 0));
        same("confirm only the trailing group of one side", "28×21+28×79=28×(21+79)", accept(
            DictationEditor.draft("28乘21加28乘79等于28乘21加79的和。", null, "", true), 0));
        same("a named difference can be used as a factor", "公式是 6×(8−2)=36", accept(
            DictationEditor.draft("公式是，六乘八减二的差等于三十六。", null, "", true), 0));
        same("check every side of an equality chain", "10×(0.1+0.2)=3/1=3", accept(
            DictationEditor.draft("十乘零点一加零点二的和等于一分之三等于三。", null, "", true), 0));
        for (String control : new String[] {
            "二乘三加四的和等于。", "三乘十减二减一的差。", "二乘三加四的和等于一乘六加八的和。",
            "「二乘三加四的和」", "请记下二乘三加四的和，晚点讨论。",
            "二乘三加四的和。", "二乘三加四的和等于十。", "二乘三加X的和等于十四。",
            "二分之一除以五百一十分之一加七十五分之一的和等于十五。",
            "一除以二减二的差等于一。", "十乘零点一加零点二的和等于三等于四。",
            "四剩左，括号九减五右，括号。", "四剩左括号九减五又括号等于。",
            "「四剩左括号九减五又括号等于十六」", "纸上写着水还剩三升，左括号里还有说明。",
            "四剩左括号二剩左括号九减五右括号右括号等于三十二。",
            "四剩左括号左括号九减五又括号又括号等于十六。",
            "Be subscript two.", "Please let A subscript one be subscript two.",
            "A subscript 1+ bee subscript 2 watts.", "A subscript 1 plus beach subscript 2.",
            "A subscript 1+ be subscript 2 plus bee subscript 3.", "A subscript 1+ be subscript 2+",
            "A subscript 1 plus be subscript 123.", "「A subscript 1+ be subscript 2」",
            "https://example.org/A subscript 1+ be subscript 2.",
            "我又括号写错了。", "一加二又括号的平方。", "左括号一加二又括号的平方厘米。",
            "左括号左括号二加三又括号又括号的平方。", "左括号一加又括号的平方。",
            "左括号一等于二又括号。", "「左括号一加二又括号的平方」",
            "我又，括号写错了。", "一加二又，括号的平方。", "左括号一加二又，括号的平方厘米。",
            "左括号左括号二加三又，括号又，括号的平方。", "左括号一加又，括号的平方。",
            "左括号一等于二又，括号。", "「左括号一加二又，括号的平方」",
            "请保留原文，左括号一加二又，括号的平方。",
            "左括号一加二右括号的平方。", "21%乘4等于50分之1。", "2008加1.5等于209.5。"
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(control, null, "", true);
            same("no formula suggestion / " + control, false, draft.formulaSuggestion);
            same("no accepted change / " + control, draft.formatted, acceptAll(draft));
        }
    }

    private static void algebraOperandReview() {
        for (String[] sample : new String[][]{
            {"十、大写字母 M，减二等于五。", "10M−2=5"},
            {"二，小写字母 A 加三等于五。", "2a+3=5"},
            {"For uppercase D plus nine equals eight.", "4D+9=8"},
            {"For a lower case m minus three equals two.", "4m−3=2"},
            {"9ine divided by opening parenthesis four lowercase t closing parenthesis equals ten.", "9÷(4t)=10"},
            {"Eight divided by open parenthsesis2 x close parenthesis equals one.", "8÷(2x)=1"},
            {"8ight divided by open parenthsesis 2 y closed parenthesis equals 2.", "8÷(2y)=2"},
            {"6ix divided by opening parenthsesis three lowercase v closing parenthesis equals four.", "6÷(3v)=4"},
            {"8ight divided by open parenthesis for lowercase m closed parenthesis equals 2.", "8÷(4m)=2"},
            {"Six divided by opening parenthsesis for uppercase Y closing parenthesis equals seven.", "6÷(4Y)=7"},
            {"八、大写字母优减九等于七。", "8U−9=7"},
            {"六小寫英文字母優加二大寫字母歐等於三十。", "6u+2O=30"},
            {"二小写字母节加三大写字母O等于9。", "2j+3O=9"},
            {"两，小写字母 J 加三，大写字母 X 等于九。", "2j+3X=9"},
            {"大写字母达不溜的平方等于十六。", "W²=16"},
            {"小写字母艾克斯的平方。", "x²"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("retain what was heard", sample[0], draft.raw);
            same("show a formula suggestion", true, draft.formulaSuggestion);
            same("decline leaves the draft alone", sample[0], draft.withAcceptedTerms(new BitSet()));
            same("confirmation inserts the intact equation", sample[1], acceptAll(draft));
        }
        String abbreviated = "F lowercase R plus one equals six.";
        DictationEditor.Draft draft = DictationEditor.draft(abbreviated, null, "", true);
        same("wait for a second reading", true, draft.canReviewNumbers());
        same("show the primary reading before confirmation", abbreviated, draft.formatted);
        same("apply the confirmed coefficient", "4r+1=6",
            acceptAll(draft.withNumberReview("four lowercase r plus one equals six")));
        for (String conflict : new String[]{
            "", "for lowercase R plus one equals six", "five lowercase r plus one equals six",
            "four uppercase R plus one equals six", "four lowercase s plus one equals six",
            "four lowercase R plus two equals six", "four lowercase R minus one equals six",
            "four lowercase R plus one equals five",
        }) {
            same("do not guess with a conflicting second reading", abbreviated, acceptAll(draft.withNumberReview(conflict)));
        }
        for (String prose : new String[]{
            "四、大写字母 J 要保留。", "四、大写字母 J。",
            "For lowercase t, press two keys.", "For lowercase a plus two other options, see the example.",
            "Type the words for lowercase r minus two equals one verbatim.",
            "5l plus lowercase m equals two.", "9ine plus three more entries.",
            "9ine divided by open parenthsesis three lowercase t equals ten.",
            "8even divided by open parenthsesis two y closed parenthesis equals two.",
            "大写字母优先显示。", "小写字母欧是示例。", "大写字母歪。", "小写字母节奏很好。",
            "原样照抄，大写字母歪的平方等于二十五。",
        }) {
            DictationEditor.Draft unchanged = DictationEditor.draft(prose, null, "", true);
            same("leave ordinary speech alone", unchanged.formatted, acceptAll(unchanged));
            same("no extra decode for ordinary speech", false, unchanged.canReviewNumbers());
        }
    }

    private static void coefficientAndBracketReview() {
        for (String[] sample : new String[][] {
            {"四小写字母 A 加一等于五。", "4a+1=5"},
            {"三大写字母 X 加二小写字母 X 等于七。", "3X+2x=7"},
            {"五字母 y 减三等于七。", "5y−3=7"},
            {"Four lower-case letter A minus two equals six.", "4a−2=6"},
            {"Five capital Z plus one equals eleven.", "5Z+1=11"},
            {"Eight divided by open parenthesis two y closed parenthesis equals two.", "8÷(2y)=2"},
            {"Nine divided by opening parenthesis three x closing parentheses equals one.", "9÷(3x)=1"},
            {"Seven divided by open parenthesis two x closes parenthesis equals one.", "7÷(2x)=1"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("retain the exact transcript", sample[0], draft.raw);
            same("format explicit math speech / " + sample[0], sample[1], draft.formatted);
            same("explicit cues do not need confirmation", false, draft.formulaSuggestion);
        }

        for (String[] sample : new String[][] {
            {"2X加一等于5。", "2X+1=5", "2x+1=5", "X → x"},
            {"公式是3X的平方加2X等于9。", "公式是 3X²+2X=9", "公式是 3x²+2x=9", "X的平方加2X → x的平方加2x"},
            {"Five Y minus two Z equals six.", "5Y−2Z=6", "5y−2z=6", "Y minus two Z → y minus two z"},
            {"6 divided by open parenthsesis 2 x closes parenthesis equals 1.",
                "6 divided by open parenthsesis 2 x closes parenthesis equals 1.", "6÷(2x)=1", "parenthsesis → parenthesis"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("inference is a review / " + sample[0], true, draft.formulaSuggestion);
            same("format without inference", sample[1], draft.formatted);
            same("decline the suggestion", sample[1], draft.withAcceptedTerms(new BitSet()));
            same("review the exact proposed span", sample[3], draft.suggestions().get(0).label());
            same("accept the suggestion", sample[2], accept(draft, 0));
            same("restore the exact transcript", sample[0], draft.raw);
        }

        for (String[] sample : new String[][] {
            {"3X加2x等于7。", "3X+2x=7"},
            {"2X加大写X等于7。", "2X+X=7"},
            {"The 3D printer is ready.", "The 3D printer is ready."},
            {"The notes say closed parenthesis and three X.", "The notes say closed parenthesis and three X."},
            {"Six divided by open parenthsesis two x equals one.",
                "Six divided by open parenthsesis two x equals one."},
            {"原样照抄 2X加一等于5。", "原样照抄 2X加一等于5。"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("preserve distinct variables and nonformulas / " + sample[0], sample[1], draft.formatted);
            same("skip unsupported case or bracket changes", false, draft.formulaSuggestion);
        }
    }

    private static void letterScriptReview() {
        for (String[] sample : new String[][] {
            {"小写字母X的小写字母N次方。", "xⁿ"},
            {"大寫英文字母x的負小寫N次方。", "X⁻ⁿ"},
            {"大写a下标小写I。", "Aᵢ"},
            {"公式是，小写X下标小写N加大写y的平方。", "公式是 xₙ+Y²"},
            {"Lower case X to the power of lowercase letter N.", "xⁿ"},
            {"Capital x to the power of negative lower-case I.", "X⁻ⁱ"},
            {"Upper case b subscript lowercase J.", "Bⱼ"},
            {"下标小写 x。", "ₓ"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("preserve the recorded case command", sample[0], draft.raw);
            same("apply the stated case during formatting / " + sample[0], sample[1], draft.formatted);
            same("stated case needs no inference", false, draft.formulaSuggestion);
        }
        for (String[] sample : new String[][] {
            {"X的N次方。", "xⁿ", "X的N → x的n"},
            {"大写X的N次方。", "Xⁿ", "N → n"},
            {"A下标I。", "aᵢ", "A下标I → a下标i"},
            {"公式是 X 下标 N", "公式是 xₙ", "X 下标 N → x 下标 n"},
            {"Capital X to the power of lowerercase N.", "Xⁿ", "lowerercase → lowercase"},
            {"Capital B Subscript lowerercase J.", "Bⱼ", "lowerercase → lowercase"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("ambiguous letters leave the formatted draft unchanged", sample[0], draft.formatted);
            same("decline a case suggestion", sample[0], draft.withAcceptedTerms(new BitSet()));
            same("review the exact proposed case change", sample[2], draft.suggestions().get(0).label());
            same("confirm the scripted term", sample[1], accept(draft, 0));
            same("restore the original letters", sample[0], draft.raw);
        }
        for (String[] sample : new String[][] {
            {"X to the power of n.", "Xⁿ"},
            {"Capital X squared.", "X²"},
            {"a subscript uppercase i.", "a subscript uppercase i."},
            {"x 的大写 N 次方。", "x 的大写 N 次方。"},
            {"a 下标小写 Q。", "a 下标小写 Q。"},
            {"请写 X 的 N 次方在第二行。", "请写 X 的 N 次方在第二行。"},
            {"X 的 N 次方等于 Y 的 N 次方。", "X 的 N 次方等于 Y 的 N 次方。"},
            {"Please write lowerercase J.", "Please write lowerercase J."}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("preserve the supported or out-of-scope reading", sample[1], draft.formatted);
            same("avoid suggesting out-of-scope case changes", false, draft.formulaSuggestion);
        }
    }

    private static void englishLetterNameReview() {
        for (String[] sample : new String[][] {
            {"Capital Are squared equals nine.", "R²=9"},
            {"Uppercase letter aitch squared.", "H²"},
            {"Lowercase you cubed equals eight.", "u³=8"},
            {"For lowercase are plus five equals nine.", "4r+5=9"},
            {"Four capital DOUBLE  YOU plus two equals six.", "4W+2=6"},
            {"7even lowercase z plus two uppercase eye equals nineteen.", "7z+2I=19"},
            {"Seven divided by opening parenthesis 2 capital are closing parenthesis equals 3.", "7÷(2R)=3"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("named letter needs confirmation", true, draft.formulaSuggestion);
            same("leave the draft alone until accepted", sample[0], draft.formatted);
            same("named letter and coefficient", sample[1], accept(draft, 0));
            same("preserve the original transcript", sample[0], draft.raw);
        }
        for (String sample : new String[] {"For lowercase are, open the settings.",
                "Please check whether lowercase bee and uppercase bee sound the same.",
                "3even lowercase z plus two uppercase y equals nineteen.",
                "Lowercase queueing takes time.", "Copy verbatim: uppercase are squared equals nine."}) {
            DictationEditor.Draft draft = DictationEditor.draft(sample, null, "", true);
            same("scope English names to complete mathematics", sample, acceptAll(draft));
            same("avoid a formula proposal in prose", false, draft.formulaSuggestion);
        }
    }

    private static void reheardAlgebra() {
        String raw = "F lowercase b plus seven equals eleven.";
        DictationEditor.Draft coefficient = DictationEditor.draft(raw, null, "", true);
        String number = "For lowercase b plus seven equals eleven.";
        DictationEditor.Draft heard = coefficient.withLetterScriptReview(number);
        same("review the coefficient only after the second reading", true, heard.letterSuggestion);
        same("review stays off in direct mode", false, DictationEditor.draft(raw, null, "", false).canReviewLetterScript());
        same("decline keeps the first draft", coefficient.formatted, heard.withAcceptedTerms(new BitSet()));
        same("accept the confirmed English coefficient", "4b+7=11", accept(heard, 0));
        same("preserve the exact recording transcript", raw, heard.raw);
        same("numeric model can confirm a clear coefficient", "4b+7=11",
            accept(coefficient.withNumberReview("Four lowercase b plus seven equals eleven."), 0));
        for (String alternate : new String[] {"F lowercase b plus seven equals eleven.",
                "Four uppercase b plus seven equals eleven.", "Four lowercase d plus seven equals eleven.",
                "Four lowercase b minus seven equals eleven.", "For lowercase b plus seven equals twelve."}) {
            same("other operands, syntax, and case must agree", coefficient, coefficient.withLetterScriptReview(alternate));
        }

        DictationEditor.Draft mandarin = DictationEditor.draft("无小写字母V加四大写字母W等于13。", null, "", true);
        same("a Mandarin coefficient remains a suggestion", true, mandarin.canReviewLetterScript());
        same("accept only with both other terms intact", "5v+4W=13",
            accept(mandarin.withLetterScriptReview("五小写字母 V 加四大写字母 W 等于十三。"), 0));
        same("a different Mandarin variable does not confirm the coefficient", mandarin,
            mandarin.withLetterScriptReview("五小写字母 U 加四大写字母 W 等于十三。"));

        DictationEditor.Draft numerator = DictationEditor.draft(
            "N divided by opening parenthesis 3 x closing parenthesis equals 1.", null, "", true);
        same("number review can check the numerator", true, numerator.canReviewNumbers());
        same("a complete alternate division can be confirmed", "9÷(3x)=1", accept(numerator.withNumberReview(
            "Nine divided by opening parenthesis three x closing parenthesis equals one."), 0));
        same("an unbalanced denominator does not confirm the numerator", numerator, numerator.withNumberReview(
            "Nine divided by opening parenthesis three x equals one."));
        same("different denominator coefficients do not confirm the numerator", numerator, numerator.withNumberReview(
            "Nine divided by opening parenthesis two x closing parenthesis equals one."));
        DictationEditor.Draft lostCase = DictationEditor.draft(
            "N divided by open parenthesis 3 y minus 1 closing parenthesis equals 2.", null, "", true);
        same("do not confirm a numerator when a compound denominator can repeat a lost case cue",
            lostCase, lostCase.withNumberReview("Nine divided by open parenthesis three y minus one closing parenthesis equals two."));
        String ambiguous = "N divided by opening parenthesis3 capital are closing parenthesis equals1.";
        DictationEditor.Draft ambiguousFormula = DictationEditor.draft(ambiguous, null, "", true);
        same("withhold a partial formula suggestion", false, ambiguousFormula.formulaSuggestion);
        same("recheck the numerator and the explicitly named divisor", true, ambiguousFormula.canReviewNumbers());
        DictationEditor.Draft combined = ambiguousFormula.withNumberReview(
            "Nine divided by opening parenthesis three capital ar closing parenthesis equals one.");
        same("apply both verified parts together", "9÷(3R)=1", accept(combined, 0));
        same("keep the unchanged raw draft", ambiguous, combined.raw);
        same("retain the draft on conflicting case", ambiguousFormula, ambiguousFormula.withNumberReview(
            "Nine divided by opening parenthesis three lowercase are closing parenthesis equals one."));
        same("retain the draft when the rehearing still reports N", ambiguousFormula, ambiguousFormula.withNumberReview(
            "N divided by opening parenthesis three capital are closing parenthesis equals one."));
        DictationEditor.Draft namedNumerator = DictationEditor.draft(
            "Capital N divided by opening parenthesis three capital are closing parenthesis equals one.", null, "", true);
        same("retain an explicitly named variable numerator", "N÷(3R)=1", accept(namedNumerator, 0));
        for (String prose : new String[] {"F lowercase letter b comes next.", "无小写字母也可以提交。",
                "N divided by a large divisor.", "Copy verbatim: F lowercase b plus one equals five."}) {
            DictationEditor.Draft normal = DictationEditor.draft(prose, null, "", true);
            same("do not rehear prose as algebra", false, normal.canReviewLetterScript());
            same("do not apply the algebra number correction to prose", normal, normal.withNumberReview(number));
        }
    }

    private static void reheardGroupedDivision() {
        for (String[] sample : new String[][] {
            {"N divided by opening parenthesis3 capital or closing parenthesis equals1.",
                "Nine divided by opening parenthesis three capital are closing parenthesis equals one.", "9÷(3R)=1"},
            {"N divided by open parenthesis 2 capital R plus one close parenthesis equals 3.",
                "9 divided by open parenthesis two capital R plus one close parenthesis equals three.", "9÷(2R+1)=3"},
            {"Capital and divided by opening parenthesis3 capital are closing parenthesis equals1.",
                "Capital N divided by opening parentheses three capital R closing parenthesis equals one.", "N÷(3R)=1"},
            {"12l divided by open parenthesis 3 uppercase L minus1 close parenthesis equals 2.",
                "Twelve divided by open parenthesis three uppercase L minus one close parenthesis equals two.", "12÷(3L−1)=2"},
            {"8 divided by opening parenthesis 4 capital W closing parenthesis=s 2.",
                "Eight divided by opening parenthesis four capital W closing parenthesis equals two.", "8÷(4W)=2"},
        }) {
            DictationEditor.Draft plain = DictationEditor.draft(sample[0], null, "", true);
            same("division waits for the other reading", false, plain.formulaSuggestion);
            DictationEditor.Draft reviewed = plain.withLetterScriptReview(sample[1]);
            same("either local decoder can confirm the division", sample[2], accept(reviewed, 0));
            same("number review confirms the same equation", sample[2], accept(plain.withNumberReview(sample[1]), 0));
            same("the original transcript remains available", sample[0], reviewed.raw);
            same("decline preserves the organized transcript", plain.formatted, reviewed.withAcceptedTerms(new BitSet()));
        }
        DictationEditor.Draft division = DictationEditor.draft(
            "N divided by opening parenthesis 2 capital R plus one closing parenthesis equals 3.", null, "", true);
        for (String alternate : new String[] {
            "Capital N divided by open parenthesis two capital R plus one close parenthesis equals three.",
            "Nine divided by open parenthesis two capital R plus one close parenthesis equals four.",
            "Nine divided by open parenthesis two R plus one close parenthesis equals three.",
            "Nine divided by open parenthesis two capital R minus one close parenthesis equals three.",
        }) {
            same("the proposed numerator and every divisor term must agree", division, division.withLetterScriptReview(alternate));
        }
        String literal = "Copy verbatim, eight divided by opening parenthesis 4 capital W closing parenthesis=s 2.";
        same("do not rehear a literal request", false, DictationEditor.draft(literal, null, "", true).canReviewLetterScript());
    }

    private static void reheardCaseCues() {
        for (String[] sample : new String[][] {
            {"For lower K R squared minus 5 equals 11.", "For lowercase r squared minus five equals eleven.", "4r²−5=11"},
            {"Lower case case squared plus 10 equals 59.", "Lowercase k squared plus ten equals fifty nine.", "k²+10=59"},
            {"Two upper K t plus six equals twelve.", "Two uppercase T plus six equals twelve.", "2T+6=12"},
            {"Lower Ku cubed minus5 equals 22.", "Lower case u cubed minus five equals twenty two.", "u³−5=22"},
            {"17 equals to lowercase are+ 11.", "Seventeen equals two lowercase r plus eleven.", "17=2r+11"},
            {"17 equals2 lowercase or+ 11.", "Seventeen equals two lowercase r plus eleven.", "17=2r+11"},
            {"Lowercase t plus 3 equals to lowercase d.",
                "Lowercase t plus three equals two lowercase d.", "t+3=2d"},
            {"Negative to lowercase K+ 13 equals 19.",
                "Negative two lowercase k plus thirteen equals nineteen.", "−2k+13=19"},
            {"Lowercase P cube+ 3 equals 128.", "Lowercase p cube plus three equals one hundred twenty eight.",
                "p³+3=128"},
            {"25 equals lowercase v square plus 9.", "Twenty five equals lowercase v squared plus nine.", "25=v²+9"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("a malformed case cue can request review", true, draft.canReviewLetterScript());
            same("no suggestion before review", false, draft.formulaSuggestion);
            DictationEditor.Draft reviewed = draft.withLetterScriptReview(sample[1]);
            same("the verified case stays a suggestion", true, reviewed.letterSuggestion);
            same("accept a complete agreeing formula", sample[2], accept(reviewed, 0));
            same("decline keeps the first draft", draft.formatted, reviewed.withAcceptedTerms(new BitSet()));
            same("keep the original transcript", sample[0], reviewed.raw);
        }
        DictationEditor.Draft draft = DictationEditor.draft("Lower K t squared plus three equals seven.", null, "", true);
        for (String reading : new String[] {"t squared plus three equals seven.",
                "Uppercase t squared plus three equals seven.", "Lowercase k squared plus three equals seven.",
                "Lowercase t squared minus three equals seven.", "Lowercase t squared plus two equals seven.",
                "Lower K t squared plus three equals seven."}) {
            same("a disagreement or missing case cue cannot confirm the formula", draft, draft.withLetterScriptReview(reading));
        }
        DictationEditor.Draft coefficient = DictationEditor.draft("17 equals to lowercase r plus eleven.", null, "", true);
        for (String reading : new String[] {"Seventeen equals to lowercase r plus eleven.",
                "Seventeen is equal to lowercase r plus eleven.", "Seventeen equals two r plus eleven.",
                "Seventeen equals two uppercase r plus eleven.", "Seventeen equals two lowercase r minus eleven.",
                "Seventeen equals too lowercase r plus eleven."}) {
            same("a coefficient needs an explicit agreeing reading", coefficient,
                coefficient.withLetterScriptReview(reading));
        }
        for (String raw : new String[] {"Visit the lower K station on Friday.",
                "Copy exactly: lower K t squared plus three equals seven.",
                "Copy exactly: seventeen equals to lowercase r plus eleven.",
                "The lowercase P cube is blue.", "The lower Ku station is closed.",
                "The subtotal equals to lowercase r labels.",
                "Twenty three is equal to lowercase r plus four.",
                "Lowercase t squared plus three equals seven."}) {
            same("a prose or already clear case cue does not request review", false,
                DictationEditor.draft(raw, null, "", true).canReviewLetterScript());
        }
    }

    private static void reheardLetterIndex() {
        for (String[] sample : new String[][] {
            {"Uppercase A Subscript lowerer K I.", "Uppercase a subscript lowercase i.", "Aᵢ"},
            {"Upper CaA Subscript lower Kci.", "Uppercase a subscript lowercase i", "Aᵢ"},
            {"Lowercase Q Subscript lowerer K I.", "Lowercase q subscript lowercase i.", "qᵢ"}
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("the isolated unresolved index can be reheard", true, draft.canReviewLetterScript());
            DictationEditor.Draft checked = draft.withLetterScriptReview(sample[1]);
            same("the second reading stays a suggestion", true, checked.letterSuggestion);
            same("raw speech is retained", draft.raw, checked.raw);
            same("declining the suggestion retains the format-only draft", draft.formatted,
                checked.withAcceptedTerms(new BitSet()));
            same("confirmation writes the formula", sample[2], accept(checked, 0));
        }
        for (String raw : new String[] {"V下标2。", "L下标啊。", "大写C下标小写字母啊。", "Capital A subscript uppercase I.",
                "Capital G subscript lower case f.", "Uppercase G subscript lower case E.",
                "请记录大写V下标啊。", "大写V下标小写R。",
                "原样照抄：大写V下标啊。" }) {
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
            same("do not reread a settled or non-formula draft / " + raw, false, draft.canReviewLetterScript());
        }
        DictationEditor.Draft draft = DictationEditor.draft("Uppercase A Subscript lowerer K I.", null, "", true);
        for (String alternate : new String[] {"Lowercase a subscript lowercase i.",
                "Uppercase b subscript lowercase i.", "Uppercase a subscript 2.",
                "Uppercase a to the power of i.", "Uppercase a subscript lowercase i plus b."}) {
            same("a different formula cannot corroborate the subscript / " + alternate, draft,
                draft.withLetterScriptReview(alternate));
        }
        same("with formatting disabled, keep the original", false,
            DictationEditor.draft(draft.raw, null, "", false).canReviewLetterScript());
    }

    private static void compoundFormulaSuggestions() {
        for (String[] example : new String[][] {
            {"七分之九等于七分之六加三的和等于一又七分之二。", "9/7=(6+3)/7=(1+2/7)"},
            {"三分之二等于三乘五的积分，之二乘五的积等于十五分之十。", "2/3=(2×5)/(3×5)=10/15"},
            {"十一乘二加三的和分之二等于五分之二十二。", "11×(2/(2+3))=22/5"},
            {"二加三的和分之七。", "7/(2+3)"},
            {"五分之左括号三加二右括号。", "(3+2)/5"},
            {"六乘三加二，整体除以八减三。", "(6×3+2)÷(8−3)"},
            {"8分之3加11分之6，加13分之5的和除以5分之2加9分之4的和。",
                "(3/8+6/11+5/13)÷(2/5+4/9)"},
            {"十六分之七加十四分之九的和分之九分之二加七分之四的和。",
                "(2/9+4/7)/(7/16+9/14)"},
            {"2乘11的积分之5，加6乘7的积分，之4减3乘8的积分之2。", "5/(2×11)+4/(6×7)−2/(3×8)"},
            {"笔记里公式是，四分之三减八分之一的差乘九分之七加八分之五的和，随后检查。",
                "笔记里公式是 (3/4−1/8)×(7/9+5/8)，随后检查。"},
            {"请记公式是，二加三的和分之七，随后检查。", "请记公式是 7/(2+3)，随后检查。"},
            {"六加二的和加四加五的和加三加一的和等于二十一。", "(6+2)+(4+5)+(3+1)=21"},
            {"二十四除以六的商乘十八除以三的商等于二十四。", "(24÷6)×(18÷3)=24"},
            {"二乘三乘四的积除以六乘四的积等于一。", "(2×3×4)÷(6×4)=1"},
            {"三乘二，再乘二乘四乘五的积等于二百四十。", "3×2×(2×4×5)=240"},
            {"四乘五乘六的积分之一等于一百二十分之一。", "1/(4×5×6)=1/120"},
            {"五分之三等于五乘四分之三乘四等于二十分之十二。", "3/5=(3×4)/(5×4)=12/20"},
            {"十六乘十六分之六十四等于四分之一。", "64/(16×16)=1/4"},
            {"108除以10加2的和等于三的平方等于9。", "108÷(10+2)=3²=9"},
            {"四除以六加十的和等于二的负二次方等于四分之一。", "4÷(6+10)=2⁻²=1/4"},
            {"四十五除以二加三的和等于左括号负三右括号的平方等于九。", "45÷(2+3)=(−3)²=9"}
        }) {
            DictationEditor.Draft review = DictationEditor.draft(example[0], null, "", true);
            same("compound formula keeps the raw transcript", example[0], review.raw);
            same("ignoring the formula keeps the formatted draft", review.formatted, review.withAcceptedTerms(new BitSet()));
            same("the compound formula requires confirmation / " + example[0], true, review.formulaSuggestion);
            same("apply the compound formula", example[1], accept(review, 0));
            same("a casual draft skips formula review", false,
                DictationEditor.draft(example[0], null, "", false).formulaSuggestion);
        }
        for (String control : new String[] {
            "三分之四分之五加六的和。", "五分之三加四的和。", "二减二的差分之三。",
            "七分之九等于七分之六加三的和等于一又七分之三。", "五分之左括号一加四。",
            "请按原文记录，公式是二加三的和分之七。", "请擦掉二加三的和分之七旁边的记号。",
            "二加三的和分之七厘米。",
            "三乘二，再乘二乘四乘五的积等于二百三十九。",
            "六加二的和乘四加五的和大于二十一。",
            "六加二的和加四加五的和等于十七厘米。",
            "照抄原文，六加二的和加四加五的和等于十七。",
            "三乘二，再乘二乘四乘五的积等于。",
            "108除以10加2的和等于三的平方等于8。",
            "六除以二加四的和等于零的零次方等于一。",
            "六除以二加四的和等于零的负一次方等于一。",
            "五分之三加六分之一的和除以七分之二减七分之二的差。",
            "三乘七的积分之二加书页上的累积积分值。",
            "三乘七的积分之二加四乘八的积分之五千克。",
            "请保留原文，公式是三乘七的积分之二加四乘八的积分之五。"
        }) {
            DictationEditor.Draft review = DictationEditor.draft(control, null, "", true);
            same("ambiguous, invalid or verbatim compound formula / " + control, false, review.formulaSuggestion);
            same("no inferred change / " + control, review.formatted, acceptAll(review));
        }
    }

    private static void measuredResultSuggestions() {
        for (String[] example : new String[][] {
            {"0.4乘2乘3.14乘1.5加0.4乘0.4乘3.14乘2等于4.7728平方米。",
                "0.4×2×3.14×1.5+0.4×0.4×3.14×2=4.7728 m²"},
            {"eight divided by two equals four kilograms per cubic meter.", "8÷2=4 kg/m³"},
            {"公式是，十 minus three 等于 seven 秒。", "公式是 10−3=7 s"},
            {"Eleven times five equals fifty five squaremm.", "11×5=55 mm²"},
            {"Twelve plus six equals eighteen cubickm.", "12+6=18 km³"},
        }) {
            String spoken = example[0];
            same("keep the raw measurement until Format", spoken, DictationEditor.draft(spoken, null, "", false).formatted);
            DictationEditor.Draft review = DictationEditor.draft(spoken, null, "", true);
            same("retain the measurement before confirmation", spoken, review.withAcceptedTerms(new BitSet()));
            same("preview the matching result with its unit", true, review.formulaSuggestion);
            same("apply the confirmed result", example[1], accept(review, 0));
            same("restore the original measurement", spoken, review.raw);
        }
        for (String spoken : new String[] {
            "九除以二等于四米。", "三加二等于五米左右。", "三米加两米等于五米。",
            "一除以零等于三千克。", "请原样照抄，算式是三乘四等于十二平方米。",
            "2 to the third power equals eighth", "八减七小于二秒。",
            "The room measures 20 squaremm.", "Seven times two equals fourteen squaremin.",
            "Twelve plus six equals nineteen cubickm.",
        }) {
            same("do not infer a measured result for " + spoken, false,
                DictationEditor.draft(spoken, null, "", true).formulaSuggestion);
        }
    }

    private static void measuredResultReview() {
        String alternate = "Ninety divided by two equals forty five kilometers per hour.";
        for (String spoken : new String[] {
            "90 divided by  two equals 45 kilometersm perph",
            "Ninety divided by two equals forty five kilometersmph.",
            "90 divided by two equals 45 kilometresm per hour.",
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(spoken, null, "", true);
            same("wait for offline confirmation of the rate", true, draft.canReviewLetterScript());
            same("only the original text is available before the review", false, draft.formulaSuggestion);
            DictationEditor.Draft checked = draft.withLetterScriptReview(alternate);
            same("preserve the exact raw transcript", spoken, checked.raw);
            same("decline keeps the original wording", spoken, checked.withAcceptedTerms(new BitSet()));
            same("confirm the units without changing the equation", "90÷2=45 km/h", accept(checked, 0));
            same("one review is enough", false, checked.canReviewLetterScript());
            same("formatting disabled skips the review", false,
                DictationEditor.draft(spoken, null, "", false).canReviewLetterScript());
            for (String mismatch : new String[] {
                "Ninety divided by two equals forty five kilometers per second.",
                "Ninety divided by two equals forty four kilometers per hour.",
                "Forty plus five equals forty five kilometers per hour.",
                "Ninety divided by two equals forty five miles per hour.",
                "The train averages forty five kilometers per hour.",
            }) {
                same("a different equation or unit cannot confirm the result", draft, draft.withLetterScriptReview(mismatch));
            }
        }
        for (String spoken : new String[] {
            "The train averages 45 kilometersm perph.",
            "F times five equals 45 kilometersm perph.",
            "90 divided by two equals 45 jewels.",
            "90 divided by two equals 44 kilometersm perph.",
            "90 divided by two equals 45 kilometers per hour.",
            "90 divided by two equals 45 kilometers per week.",
        }) {
            same("skip a recognized rate or an unrelated phrase", false,
                DictationEditor.draft(spoken, null, "", true).canReviewLetterScript());
        }
    }

    private static void energyResultSuggestions() {
        for (String[] example : new String[][] {
            {"Kinetic energy, fourteen plus eight equals twenty-two jewels.", "Kinetic energy, 14+8=22 J"},
            {"Energy in joules. 1.5 plus 6.5 equals eight.", "Energy in joules. 1.5+6.5=8 J"},
            {"Thermal energy in Js 59 minus 14 equals 45.", "Thermal energy in Js 59−14=45 J"},
            {"Work done in kilojoules: 9 divided by 3 equals 3.", "Work done in kilojoules: 9÷3=3 kJ"},
            {"Energy reading: 4 times 2 equals 8 kilojoules.", "Energy reading: 4×2=8 kJ"},
            {"Jewelry inventory. Nine times 5 equals 45 joules.", "Jewelry inventory. Nine times 5 equals 45 jewels."},
            {"Gem count, Eight times seven equals 56 joules.", "Gem count, Eight times seven equals 56 jewels."},
            {"三乘七等于二十一焦耳。", "3×7=21 J"},
        }) {
            String spoken = example[0];
            DictationEditor.Draft review = DictationEditor.draft(spoken, null, "", true);
            same("show exactly one suggestion with the stated context", 1, review.suggestions().size());
            same("keep the original draft until confirmation", spoken, review.formatted);
            same("apply only the confirmed text", example[1], accept(review, 0));
            same("restore the original draft", spoken, review.raw);
            same("ordinary dictation stays raw", spoken, DictationEditor.draft(spoken, null, "", false).formatted);
        }
        String ambiguous = "Nine times two equals eighteen joules.";
        DictationEditor.Draft review = DictationEditor.draft(ambiguous, null, "", true);
        same("bare homophones have two separate choices", 2, review.suggestions().size());
        same("the physics interpretation is available", "9×2=18 J", accept(review, 0));
        same("the literal count interpretation is available", "Nine times two equals eighteen jewels.", accept(review, 1));
        same("the two interpretations cannot be applied together", ambiguous, acceptAll(review));
        String named = "Energy calculation. Four times nine equals thirty-six joules.";
        review = DictationEditor.draft(named, null, "", true);
        same("an energy heading without a stated unit still has two choices", 2, review.suggestions().size());
        same("keep the energy interpretation first", "Energy calculation. 4×9=36 J", accept(review, 0));
        same("the count spelling stays selectable", "Energy calculation. Four times nine equals thirty-six jewels.",
            accept(review, 1));
        same("keep the spoken text available", named, review.raw);
        for (String spoken : new String[] {
            "Energy calculation. Twenty-one plus eighteen equals thirty-nine.",
            "Energy calculation. Eight times nine equals seventy-one joules.",
            "Energy in jos 7 plus 15 equals 22.", "Energy reading. 4 times two equals eight gels.",
            "Energy in joules. Six times six equals thirty-six kilojoules.",
            "Energy in J, 20 times 2 equals 40 watts.", "Energy in kilojoules, 20 times 2 equals 40 joules.",
            "Energy in joules. Four times twelve equals forty-eight, give or take two.",
            "Energy in joules. We first measured the temperature.",
            "Jewelry inventory. Nine times five equals forty-five jewels.",
            "Gem count. Nine times five equals forty-six joules.",
            "Nine times two equals eighteen jewels.",
        }) {
            DictationEditor.Draft untouched = DictationEditor.draft(spoken, null, "", true);
            same("ambiguous or invalid speech leaves no new suggestion / " + spoken, 0, untouched.suggestions().size());
            same("keep the original draft", spoken, untouched.raw);
        }
    }

    private static void energyUnitReview() {
        String original = "Energy calculation 8 times 7 equals 56 gels.";
        String exact = "Energy calculation. Eight times seven equals fifty-six joules.";
        DictationEditor.Draft draft = DictationEditor.draft(original, null, "", true);
        same("a suspect unit in a complete energy formula is eligible", true, draft.canReviewEnergyUnit());
        same("there is no guess before corroboration", 0, draft.suggestions().size());
        DictationEditor.Draft reviewed = draft.withEnergyUnitReview(exact);
        same("rehearing provides a suggestion", true, reviewed.reheardFormula());
        same("the original is still the editable draft", original, reviewed.formatted);
        same("confirm the matched result and unit", "Energy calculation 8×7=56 J", accept(reviewed, 0));
        same("undo can recover the exact transcript", original, reviewed.raw);
        for (String alternate : new String[] {
            "", "Energy calculation. Eight times seven equals fifty-seven joules.",
            "Energy calculation. Seven times eight equals fifty-six joules.",
            "Energy calculation. Eight times seven equals fifty-six kilojoules.",
            "Energy calculation. Eight times seven equals fifty-six jewels.",
            "Energy in J. Eight times seven equals fifty-six joules.",
            "Thermal energy. Eight times seven equals fifty-six joules.",
            "Eight times seven equals fifty-six joules.",
        }) {
            same("disagreement leaves the draft untouched / " + alternate, draft, draft.withEnergyUnitReview(alternate));
        }
        for (String ineligible : new String[] {
            "Energy calculation. Eight times seven equals fifty-seven gels.",
            "Energy calculation. Eight times seven equals fifty-six watts.",
            "Eight times seven equals fifty-six gels.",
            "Gem count. Eight times seven equals fifty-six gels.",
            "Energy in J. Eight times seven equals fifty-six gels.",
            "Energy calculation. Eight times seven equals fifty-six gels for the sample.",
        }) {
            same("leave this reading untouched / " + ineligible, false,
                DictationEditor.draft(ineligible, null, "", true).canReviewEnergyUnit());
        }
        DictationEditor.Draft plain = DictationEditor.draft(original, null, "", false);
        same("raw-only mode has no recheck", false, plain.canReviewEnergyUnit());
        same("raw-only text stays verbatim", original, plain.withEnergyUnitReview(exact).formatted);
    }

    private static void namedFormulaOperands() {
        for (String[] example : new String[][] {
            {"三乘三乘三除以一乘一乘一的积。", "3×3×3÷(1×1×1)"},
            {"六除以二乘三的积", "6÷(2×3)"},
            {"七分之五乘一除以二十一分之十的商。", "5/7×(1÷(10/21))"},
            {"五乘七加二的和等于四十五。", "5×(7+2)=45"},
            {"七分之二除以四分之一与七分之一的和等于十一分之八。", "2/7÷((1/4)+1/7)=8/11"},
            {"四除以三减一的差。", "4÷(3−1)"},
            {"一百二十除以二乘五的積乘三。", "120÷(2×5)×3"},
            {"0.8乘7.2加X的和除以0.8等于7.92除以0.8。", "0.8×(7.2+X)÷0.8=7.92÷0.8"},
            {"A乘3X加7Y加Z的和加B乘2X加5Y加Z的和等于X加3Y加Z。",
                "A×(3X+7Y+Z)+B×(2X+5Y+Z)=X+3Y+Z"},
            {"算式是，六除以二乘三的积，随后检查。", "算式是 6÷(2×3)，随后检查。"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(example[0], null, "", true);
            same("scope remains a suggestion / " + example[0], true, draft.formulaSuggestion);
            same("original words stay available", example[0], draft.raw);
            same("declining keeps the original scope", draft.formatted, draft.withAcceptedTerms(new BitSet()));
            same("accepted scope preserves operands and case", example[1], accept(draft, 0));
            same("raw mode preserves the original text", example[0],
                DictationEditor.draft(example[0], null, "", false).formatted);
        }
        for (String text : new String[] {
            "三乘十减二减一的差。", "三乘二十四除以四除以三的商。",
            "六除以零乘三的积。", "六除以二乘三的积等于五。",
            "六除以二乘三的积平方米。", "请照抄算式是六除以二乘三的积。",
            "分了六批，再把两乘三的积记录下来。", "三乘根号X的平方加Y的和等于九。",
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(text, null, "", true);
            same("leave invalid or ambiguous scope intact / " + text, false, draft.formulaSuggestion);
        }
    }

    private static void namedCalculationsWithConjunctions() {
        same("product of two operands", "(7×8)", SpokenFormula.format("七与八的积"));
        same("traditional product wording", "(9×4)", SpokenFormula.format("九與四之積"));
        same("ordered difference", "(4−9)", SpokenFormula.format("四与九的差"));
        same("power applies to the quotient", "(16÷4)²", SpokenFormula.format("十六与四的商的平方"));
        for (String[] example : new String[][] {
            {"二十四除以三与四的积。", "24÷(3×4)"},
            {"二乘三与四的积的平方等于二百八十八。", "2×(3×4)²=288"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(example[0], null, "", true);
            same("scope remains open until confirmed", example[0], draft.formatted);
            same("accept the named calculation", example[1], accept(draft, 0));
            same("raw speech remains available", example[0], draft.raw);
        }
        for (String text : new String[] {"七与八的积分快过期了。", "请照抄公式是七与八的积。",
                                         "二十除以三与四的积等于五。", "一百除以十与零的商等于二十。"}) {
            DictationEditor.Draft draft = DictationEditor.draft(text, null, "", true);
            same("retain source wording", text, draft.formatted);
            same("no proposal when the scope is unjustified", false, draft.formulaSuggestion);
        }
    }

    private static void formulaBoundarySuggestions() {
        for (String[] example : new String[][] {
            {"24乘括号8分之3除以6加12分之5括号。", "24×(3/8÷6+5/12)"},
            {"括号三加五括号乘括号二减一括号。", "(3+5)×(2−1)"},
            {"二乘括号三加括号四乘五括号括号", "2×(3+(4×5))"},
            {"左括号二分之一加七分之三括号乘九", "(1/2+3/7)×9"},
            {"括号二十一减十三右括号除以四", "(21−13)÷4"},
            {"等于七分之三加十一分之五。", "=3/7+5/11"},
            {"等於，九加二的和等于十一。", "=(9+2)=11"},
            {"等于负五。", "=−5"},
            {"等于五。", "=5"},
            {"等于九点七五。", "=9.75"},
            {"等于七加五的和分之二", "=2/(7+5)"},
            {"等于七分之三加九分之四的和除以五分之一加十一分之二的和", "=(3/7+4/9)÷(1/5+2/11)"},
            {"公式是，等于括号四加六括号乘三等于三十，随后检查。", "公式是 =(4+6)×3=30，随后检查。"}
        }) {
            DictationEditor.Draft direct = DictationEditor.draft(example[0], null, "", false);
            same("direct speech stays raw", example[0], direct.formatted);
            same("a direct draft does not infer formula boundaries", false, direct.formulaSuggestion);
            DictationEditor.Draft review = DictationEditor.draft(example[0], null, "", true);
            same("formula boundary is inferred only on review / " + example[0], true, review.formulaSuggestion);
            same("skipping the proposal keeps the organized draft", review.formatted, review.withAcceptedTerms(new BitSet()));
            same("confirm the rendered formula / " + example[0], example[1], accept(review, 0));
        }
        for (String raw : new String[] {
            "二乘括号三加四。", "九加三括号。", "等于四加括号二减一。",
            "括号七加九括号乘二等于三十。", "等于十一加四等于十六。",
            "等于六除以括号三减三括号。", "等于二加。", "等于七个人一起休息。", "等于三十加二再乘四",
            "括号里面记得写清楚单位。", "原样记录，等于五加四。", "请保留原文，等于五加七。",
            "等于六分之五乘七乘十二乘五分之二的积。",
            "等于四分之三加四分之一的和加十四分之五加十四分之九的和。",
            "等于九十九分之一百零四加三十三分之一百零四的和除以九十九分之一百加三十三分之一百的和等于二十五分之二十六。",
            "「等于七分之三加十一分之五」", "本周的销量等于上周的两倍。", "左括号三加四右括号乘五。"
        }) {
            same("no inferred boundaries / " + raw, false, DictationEditor.draft(raw, null, "", true).formulaSuggestion);
        }
    }

    private static void formulaBoundaryNumberReview() {
        for (String[] example : new String[][] {
            {"等于7分之315加9分之4。", "等于七分之三十五加九分之四", "=35/7+4/9"},
            {"八乘括号5分之214减6分之5括号。", "八乘括号五分之二十四减六分之五括号", "8×(24/5−5/6)"},
            {"等于9分之312与6分之5的和乘2分之9。", "等于九分之三十二与六分之五的和乘二分之九",
                "=(32/9+5/6)×(9/2)"},
            {"公式是，等于7分之315加9分之4，随后检查。", "公式是等于七分之三十五加九分之四",
                "公式是 =35/7+4/9，随后检查。"},
        }) {
            String raw = example[0];
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
            same("boundary suggestion waits for an independent place value / " + raw, false, draft.formulaSuggestion);
            same("the place value can be checked on request", true, draft.canReviewNumbers());
            same("hearing the same Arabic digits is insufficient", draft, draft.withNumberReview(raw));
            DictationEditor.Draft confirmed = draft.withNumberReview(example[1]);
            same("confirmation uses the full expression and verified operand / " + raw, example[2], accept(confirmed, 0));
            same("skip the proposed digit and boundary changes", draft.formatted,
                confirmed.withAcceptedTerms(new BitSet()));
            same("retain the original utterance", raw, confirmed.raw);
            same("number review stays off in the direct draft", false,
                DictationEditor.draft(raw, null, "", false).canReviewNumbers());
        }
        String reading = "等于十一分之四加七分之218。";
        DictationEditor.Draft draft = DictationEditor.draft(reading, null, "", true);
        same("corroborated hundreds are kept", "=4/11+218/7",
            accept(draft.withNumberReview("等于十一分之四加七分之二百一十八"), 0));
        for (String alternate : new String[] {
            "二十八", "等于十一分之四加七分之28", "等于十一分之五加七分之二十八",
            "等于十一分之四减七分之二十八", "等于十一分之四加七分之二十九",
            "等于十一分之二百一十八加七分之218", "照抄等于十一分之四加七分之二十八"
        }) {
            same("the full reading must corroborate the same operand / " + alternate, draft, draft.withNumberReview(alternate));
        }
        DictationEditor.Draft repeated = DictationEditor.draft("等于7分之218加9分之28。", null, "", true);
        same("place value in a different operand does not justify the change", repeated,
            repeated.withNumberReview("等于七分之28加九分之二十八"));
        same("numbers already spelled in place values need no additional decode", "=4/11+218/7",
            accept(DictationEditor.draft("等于十一分之四加七分之二百一十八。", null, "", true), 0));
        same("two suspect numerals cannot be validated by only one explicit reading", false,
            DictationEditor.draft("等于7分之218加9分之218。", null, "", true)
                .withNumberReview("等于七分之二百一十八加九分之218").formulaSuggestion);
    }

    private static void poweredMultiplicationReview() {
        for (String[] example : new String[][] {
            {"24乘105等于2的3次方程3的平方乘5乘7。", "24×105=2³×3²×5×7"},
            {"421200等于二的4次方程，三的4次方程5的平方乘13。", "421200=2⁴×3⁴×5²×13"},
            {"5的4次方乘7的6次方乘5的6次方乘7的4次方等于35的4次方程，35的6次方等于35的10次方。",
                "5⁴×7⁶×5⁶×7⁴=35⁴×35⁶=35¹⁰"},
            {"2的5次方程3的平方，再乘6等于1728。", "2⁵×3²×6=1728"},
            {"公式是二的三次方程五等于四十，随后检查。", "公式是 2³×5=40，随后检查。"}
        }) {
            String raw = example[0];
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
            same("operator suggestion requires confirmation", true, draft.formulaSuggestion);
            same("declining keeps the original draft", raw, draft.withAcceptedTerms(new BitSet()));
            same("accept corroborated multiplication", example[1], accept(draft, 0));
            same("recovered operation keeps raw speech", raw, draft.raw);
        }
        for (String raw : new String[] {
            "请解三次方程三乘x等于一。", "二的三次方程五。", "二的三次方程五等于四十一。",
            "二的三次方程五等于四十等于四十一。", "照抄二的三次方程五等于四十。",
            "2的5次方程3的平方，再乘6等于1729。",
            "二的三次方程五等于四十厘米。", "二的三次方程五等于四十，另外记一下。"
        }) {
            same("operator suggestion applies only to supported true equations / " + raw,
                false, DictationEditor.draft(raw, null, "", true).formulaSuggestion);
        }
    }

    private static void compoundNumberReview() {
        String raw = "16分之213乘23分之8的积乘13分之15加2分之1的和。";
        String reread = "十六分之二十三乘二十三分之八的积乘十三分之十五加二分之一的和";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("the original compound formula remains intact", raw, draft.formatted);
        same("recognizable place-value ambiguity asks for a reread", true, draft.canReviewNumbers());
        same("do not suggest a compound formula with uncertain numbers", false, draft.formulaSuggestion);
        DictationEditor.Draft confirmed = draft.withNumberReview(reread);
        same("a matching full reread confirms a spoken tens value", "(23/16×(8/23))×(15/13+1/2)", accept(confirmed, 0));
        same("rejecting the suggestion keeps the original compound formula", raw, confirmed.withAcceptedTerms(new BitSet()));
        same("the original edit is still available", raw, confirmed.raw);
        same("agreeing readings preserve a legitimate three-digit number", "(213/16×(8/23))×(15/13+1/2)",
            accept(draft.withNumberReview(reread.replace("之二十三", "之二百一十三")), 0));
        for (String alternate : new String[] {
            "二十三", reread.replace("之二十三", "之23"), reread.replace("之二十三", "之二十四"),
            reread.replace("之八", "之九"), reread.replace("的积乘", "的积除以"), "照抄" + reread,
        }) {
            same("no compound formula suggestion when the second reading conflicts / " + alternate,
                draft, draft.withNumberReview(alternate));
        }
        same("compound number review stays off for ordinary notes", false,
            DictationEditor.draft("把这两组的和和213页的积记录下来。", null, "", true).canReviewNumbers());
        same("compound number review stays off without a format request", false,
            DictationEditor.draft(raw, null, "", false).canReviewNumbers());
    }

    private static void namedFractionPlaceValueReview() {
        for (String[] example : new String[][] {
            {"64分之315除以8分之1加4分之3的和。", "六十四分之三十五除以八分之一加四分之三的和",
                "35/64÷((1/8)+3/4)", "三十五", "三百一十五", "315/64÷((1/8)+3/4)", "35"},
            {"10分之9除以610分之1加75分之1的和。", "十分之九除以六十分之一加七十五分之一的和",
                "9/10÷((1/60)+1/75)", "六十", "六百一十", "9/10÷((1/610)+1/75)", "60"}
        }) {
            String raw = example[0];
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
            same("a named fraction with uncertain place value waits for the reread", false, draft.formulaSuggestion);
            same("a brief fraction reread can be requested on Format", true, draft.canReviewNumbers());
            DictationEditor.Draft confirmed = draft.withNumberReview(example[1]);
            same("drop the extra digit only in the confirmed fraction", example[2], accept(confirmed, 0));
            same("declining keeps the original fraction text", raw, confirmed.withAcceptedTerms(new BitSet()));
            same("the raw fraction is recoverable", raw, confirmed.raw);
            same("an explicitly spoken three-digit operand remains intact", example[5],
                accept(draft.withNumberReview(example[1].replace(example[3], example[4])), 0));
            for (String alternate : new String[] {raw, "", example[3], "照抄" + example[1],
                    example[1].replace(example[3], example[6]),
                    example[1].replace("加", "减").replace("的和", "的差")}) {
                same("an unconfirmed or conflicting reading gives no formula", draft, draft.withNumberReview(alternate));
            }
            same("raw dictation does not request formula review", false,
                DictationEditor.draft(raw, null, "", false).canReviewNumbers());
        }
        DictationEditor.Draft duplicate = DictationEditor.draft("64分之315除以8分之1加4分之35的和。", null, "", true);
        same("a number spelled in another fraction does not confirm the changed operand", duplicate,
            duplicate.withNumberReview("六十四分之35除以八分之一加四分之三十五的和"));
        same("multiple uncertain operands wait for explicit phrasing", false,
            DictationEditor.draft("64分之315除以610分之1加4分之3的和。", null, "", true)
                .withNumberReview("六十四分之三十五除以610分之一加四分之三的和").formulaSuggestion);
    }

    private static void namedSumMultiplierReview() {
        for (String[] example : new String[][] {
            {"12乘10加10乘10加12乘10的和乘2等于680。", "(12×10+10×10+12×10)×2=680"},
            {"一加二乘三加四乘五加六的和乘七加八乘九等于三百零三。", "(1+2×3+4×5+6)×7+8×9=303"},
            {"1加2乘3加4乘5加6的和乘7加8乘9等于303。", "(1+2×3+4×5+6)×7+8×9=303"},
            {"七十八等于三乘五加三乘五加三乘三的和乘二。", "78=(3×5+3×5+3×3)×2"},
        }) {
            String raw = example[0];
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
            same("the pending suggestion does not rewrite the raw sum", raw, draft.withAcceptedTerms(new BitSet()));
            same("the named sum of products is one operand", example[1], accept(draft, 0));
            same("raw dictation does not infer the parentheses", false,
                DictationEditor.draft(raw, null, "", false).formulaSuggestion);
        }
        for (String raw : new String[] {
            "12乘10加10乘10加12乘10的和乘2等于681。", "12乘10加10乘10加12乘10的和乘2。",
            "照抄12乘10加10乘10加12乘10的和乘2等于680。", "12乘10加10乘10加12乘10的和乘2等于680等于679。"
        }) {
            same("a named sum needs support from the full equality", false,
                DictationEditor.draft(raw, null, "", true).formulaSuggestion);
        }
    }

    private static void alternativeFormulaScopes() {
        for (String[] sample : new String[][] {
            {"6乘6加4乘8加9的和乘4加1等于309。", "6×6+4×(8+9)×4+1=309", "(6×6+4×8+9)×4+1=309"},
            {"309等于六乘六加四乘八加九的和乘四加一。", "309=6×6+4×(8+9)×4+1", "309=(6×6+4×8+9)×4+1"},
            {"50分之7乘16分之9加27分之5的和。", "7/50×(9/16+5/27)", "(7/50×(9/16)+5/27)"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("ambiguous scope waits for confirmation", sample[0], draft.formatted);
            same("exactly two valid groupings", 2, draft.suggestions().size());
            same("select the first grouping", sample[1], accept(draft, 0));
            same("select the second grouping", sample[2], accept(draft, 1));
            same("the two groupings cannot be applied together", sample[0], acceptAll(draft));
            same("raw mode has no inferred scope", false,
                DictationEditor.draft(sample[0], null, "", false).formulaSuggestion);
        }
        for (String control : new String[] {
            "6乘6加4乘8加9的和乘4加1等于308。",
            "请照抄50分之7乘16分之9加27分之5的和。",
            "50分之7千克乘16分之9加27分之5的和。",
            "50分之7乘0分之9加27分之5的和。",
            "50分之217乘16分之9加27分之5的和。",
        }) {
            same("do not guess the brackets", false, DictationEditor.draft(control, null, "", true).formulaSuggestion);
        }
    }

    private static void algebraFractionSuggestions() {
        for (String[] sample : new String[][] {
            {"5分之2X除以5分之2等于5分之1除以5分之2。", "(2/5)X÷(2/5)=1/5÷(2/5)", "(2/5)x÷(2/5)=1/5÷(2/5)"},
            {"540乘B分之A。", "540×(A/B)", "540×(a/b)"},
            {"七分之六小写字母 X 乘六分之七等于四十二。", "(6/7)x×(7/6)=42"},
            {"大写字母 B 分之小写字母 A 等于三。", "a/B=3"},
            {"A分之a等于三。", "a/A=3"},
            {"五分之二小写字母艾克斯的平方。", "(2/5)x²"},
            {"六除以左括号五分之二 X 右括号等于三。", "6÷((2/5)X)=3", "6÷((2/5)x)=3"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(sample[0], null, "", true);
            same("raw draft is recoverable / " + sample[0], sample[0], draft.raw);
            same("algebra fraction waits for review / " + sample[0], sample[0], draft.formatted);
            same("only complete alternative forms", sample.length - 1, draft.suggestions().size());
            for (int i = 1; i < sample.length; i++) {
                same("confirm algebra fraction", sample[i], accept(draft, i - 1));
            }
            if (sample.length > 2) same("choices cannot be combined", sample[0], acceptAll(draft));
            same("formatting off disables review", false,
                DictationEditor.draft(sample[0], null, "", false).formulaSuggestion);
        }
        for (String control : new String[] {
            "0分之A等于三。", "B分之A等于。", "请照抄五分之二X。",
            "少了五分之二X。", "二分之一下雨。", "六除以五分之二X等于三。",
            "六除以二x加五分之二Y等于三。", "五分之二公斤乘 B 分之 A。",
        }) {
            same("leave ambiguous or incomplete fraction alone / " + control, false,
                DictationEditor.draft(control, null, "", true).formulaSuggestion);
        }
    }

    private static void fractionVariableReview() {
        String raw = "11分之5小写字母 C 加3分之2等于7。";
        String second = "十一分之五小写字母 Z 加三分之二等于七。";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("an explicit variable in a fractional coefficient can be reviewed", true, draft.canReviewLetterScript());
        same("an explicit fractional reading can try a short silent tail", true, draft.canReviewFractionWithPaddedTail());
        same("keep the first known formula before listening again", "(5/11)c+2/3=7", accept(draft, 0));
        DictationEditor.Draft heard = draft.withLetterScriptReview(second);
        same("retain the original dictated text", raw, heard.raw);
        same("the original letter stays an option", "(5/11)c+2/3=7", accept(heard, 0));
        same("offer the second reading for confirmation", "(5/11)z+2/3=7", accept(heard, 1));
        same("the unconfirmed draft survives rehearing", draft.formatted, heard.withAcceptedTerms(new BitSet()));
        same("do not rehear a completed review", false, heard.canReviewLetterScript());
        same("do not pad a review that already offers both readings", false, heard.canReviewFractionWithPaddedTail());
        for (String mismatch : new String[] {
            "", "小写字母 Z", second.replace("小写", "大写"), second.replace("小写字母 ", ""),
            second.replace("等于七", "等于八"), second.replace("加三", "减三"), "原样记录" + second,
            "十一分之五小写字母 C 加三分之二等于七。"
        }) {
            same("decline another reading without matching context", draft, draft.withLetterScriptReview(mismatch));
        }
        DictationEditor.Draft unclear = DictationEditor.draft("12分之5小写字母句乘9。", null, "", true);
        same("offer a complete formula when the variable was unclear", "(5/12)g×9",
            accept(unclear.withLetterScriptReview("十二分之五小写字母 G 乘九。"), 0));
        same("a comma may interrupt an explicitly named fractional coefficient", "7÷((3/5)y)",
            accept(DictationEditor.draft("7除以左括号5分之3，小写字母Y右括号。", null, "", true), 0));
        same("never ask to infer a variable while copying prose", false,
            DictationEditor.draft("照抄" + raw, null, "", true).canReviewLetterScript());
        same("inference requires Format", false, DictationEditor.draft(raw, null, "", false).canReviewLetterScript());
        for (String excluded : new String[] { "照抄" + raw, raw.replace("小写字母 ", ""), "小写字母 C 的平方" }) {
            same("no padded retry outside a parsed explicit fraction / " + excluded, false,
                DictationEditor.draft(excluded, null, "", true).canReviewFractionWithPaddedTail());
        }
        same("a padded retry also requires Format", false,
            DictationEditor.draft(raw, null, "", false).canReviewFractionWithPaddedTail());
    }

    private static void repeatedTeenDenominatorReview() {
        String raw = "4分之1乘101分之2加3分之1乘101分之3加12分之5乘11分之4等于66分之19。";
        String second = "四分之一乘十一分之二加三分之一乘十一分之三加十二分之五乘十一分之四等于六十六分之十九";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("request a literal second reading", true, draft.canReviewNumbers());
        same("leave the recognized numbers before confirmation", false, draft.formulaSuggestion);
        DictationEditor.Draft heard = draft.withNumberReview(second);
        same("two matching spoken denominators restore the exact equality", "1/4×(2/11)+1/3×(3/11)+5/12×(4/11)=19/66",
            accept(heard, 0));
        same("unconfirmed numbers stay intact", draft.formatted, heard.withAcceptedTerms(new BitSet()));
        same("raw numbers stay recoverable", raw, heard.raw);
        for (String mismatch : new String[] {
            "", "十一分之二", second.replace("十一", "11"), second.replaceFirst("十一", "11"),
            second.replaceFirst("十一", "一百零一"), second.replace("十九", "十八"),
            second.replace("加三分之", "减三分之"), "照抄" + second
        }) {
            same("a matching fraction spelling and equality are both required", draft, draft.withNumberReview(mismatch));
        }
        DictationEditor.Draft actual = DictationEditor.draft("101分之3加101分之5等于101分之8。", null, "", true);
        same("valid hundreds cannot be replaced by a second equally valid equation", actual,
            actual.withNumberReview("十一分之三加十一分之五等于十一分之八"));
    }

    private static void unclearFractionReview() {
        String raw = "几分之1乘34乘7乘17分之2。";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("unclear denominator can be reheard", true, draft.canReviewNumbers());
        same("no denominator suggestion before rehearing", false, draft.formulaSuggestion);
        DictationEditor.Draft heard = draft.withNumberReview("七分之一乘三十四乘七乘十七分之二");
        same("only the alternate with unchanged operands supplies the denominator", "1/7×34×7×(2/17)", accept(heard, 0));
        same("the original is recoverable", raw, heard.raw);
        for (String mismatch : new String[]{raw, "七分之一乘三十四", "七分之一乘三十四乘六乘十七分之二",
                "七分之一乘三十四除以七乘十七分之二", "零分之一乘三十四乘七乘十七分之二"}) {
            same("reject the mismatching fraction reading", draft, draft.withNumberReview(mismatch));
        }
        for (String control : new String[]{"几分之一？", "我先算几分之一加七分之二。", "几分之一加几分之二。",
                "照抄几分之一加七分之二。"}) {
            same("leave intentionally unclear quantities intact", false,
                DictationEditor.draft(control, null, "", true).canReviewNumbers());
        }
        String filler = "9分之5加8分之11加8分之5加9分之4哼。";
        DictationEditor.Draft cleanup = DictationEditor.draft(filler, null, "", true);
        same("the filler and fraction remain in the unconfirmed draft", filler, cleanup.formatted);
        same("a complete fraction calculation can leave out trailing filler", "5/9+11/8+5/8+4/9", accept(cleanup, 0));
        for (String control : new String[]{"八分之一嗯。", "你先把八分之一和九分之二记下来，嗯。",
                "八分之一加九分之二嗯再看看。", "请照录八分之一加九分之二嗯。"}) {
            same("retain the terminal word in prose or quotes", false,
                DictationEditor.draft(control, null, "", true).formulaSuggestion);
        }
    }

    private static void misnormalizedTensReview() {
        String raw = "1加2的和乘1加3加3的平方，加三的立方的和乘1加317的和等于4560。";
        String literal = "一加二的和乘一加三加三的平方加三的立方的和乘一加三十七的和等于四千五百六十";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("on-demand number review for suspected extra digit", true, draft.canReviewNumbers());
        same("arithmetic alone does not guess a tens operand", false, draft.formulaSuggestion);
        DictationEditor.Draft confirmed = draft.withNumberReview(literal);
        same("the whole expression corroborates the spoken tens",
            "(1+2)×(1+3+3²+3³)×(1+37)=4560", accept(confirmed, 0));
        same("the draft with extra digit is available again", raw, confirmed.raw);
        same("retaining the uncorrected format leaves the reading intact", raw,
            confirmed.withAcceptedTerms(new BitSet()));
        for (String alternate : new String[] {
            "三十七", "", literal.replace("三十七", "37"), literal.replace("三十七", "三百一十七"),
            literal.replace("四千五百六十", "四千五百六十一"), literal.replace("乘一加", "加一加"),
            "照抄" + literal
        }) {
            same("no suggestion with a partial or conflicting reading / " + alternate,
                draft, draft.withNumberReview(alternate));
        }
        DictationEditor.Draft known = DictationEditor.draft("6加317等于323。", null, "", true);
        same("a valid three-digit operand remains literal", known, known.withNumberReview("六加三十七等于四十三"));
    }

    private static void fractionSpeechReview() {
        String raw = "笔记里的公式是2，有5分之1加3有5分之2等于5又5分之3，最后核对。";
        DictationEditor.Draft mixed = DictationEditor.draft(raw, null, "", true);
        same("before confirming the mixed fractions", raw, mixed.formatted);
        same("the accepted formula retains surrounding prose",
            "笔记里的公式是 (2+1/5)+(3+2/5)=(5+3/5)，最后核对。", accept(mixed, 0));
        same("a transcription with an incorrect answer can still contain a mixed fraction", "(2+1/4)×2=5",
            accept(DictationEditor.draft("二有四分之一乘二等于五。", null, "", true), 0));
        for (String control : new String[] {"项目二有三分之一的人参加。", "「二有三分之一加一」",
                "算式是二有三分之四加一", "二有四分之一加", "照抄算式是二有四分之一加一",
                "一杯半加二有三分之一", "1.2有四分之一加二。" }) {
            same("do not interpret prose or an incomplete mixed fraction / " + control, false,
                DictationEditor.draft(control, null, "", true).formulaSuggestion);
        }

        raw = "二分之一除以410分之1加120分之1的和等于十五。";
        DictationEditor.Draft fraction = DictationEditor.draft(raw, null, "", true);
        same("an uncertain denominator can be checked on Format", true, fraction.canReviewNumbers());
        same("no denominator change from arithmetic alone", false, fraction.formulaSuggestion);
        DictationEditor.Draft confirmed = fraction.withNumberReview("二分之一除以四十分之一加一百二十分之一的和等于十五");
        same("second reading confirms the entire denominator and bracket scope", "1/2÷((1/40)+1/120)=15",
            accept(confirmed, 0));
        same("declining the review leaves the draft intact", raw, confirmed.withAcceptedTerms(new BitSet()));
        same("raw speech remains available after accepting", raw, confirmed.raw);
        for (String alternate : new String[] {"", "四十分之一", "二分之一除以四百一十分之一加一百二十分之一的和等于十五",
                "二分之一除以四十分之一加一百二十分之一的和等于十六",
                "二分之一除以四十分之一减一百二十分之一的差等于三十"}) {
            same("conflicting or partial readings leave the formula alone / " + alternate, fraction,
                fraction.withNumberReview(alternate));
        }
        raw = "一乘410分之一等于410分之一。";
        DictationEditor.Draft literal = DictationEditor.draft(raw, null, "", true);
        same("an actual three-digit denominator is valid", "1×(1/410)=1/410", literal.formatted);
        same("a true equation cannot be overwritten by a second interpretation", literal,
            literal.withNumberReview("一乘四十分之一等于四十分之一"));
    }

    private static void formulaHeadings() {
        String raw = "笔记里补一道题，算式16加上2分之1等于6.5，先核对分母。";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("a misheard heading keeps the original recording text", raw, draft.raw);
        same("formatting alone keeps both readings unconfirmed", raw, draft.formatted);
        same("the user sees the corrected expression", "算式16加上2分之1等于6.5 → 算式是 6+1/2=6.5",
            draft.suggestions().get(0).label());
        same("a confirmed correction retains the note around the equation", "笔记里补一道题，算式是 6+1/2=6.5，先核对分母。",
            accept(draft, 0));
        same("the other formula in the same note stays independent", "检查算式是 7²=49，另外写公式是 8÷2=4。",
            accept(DictationEditor.draft("检查算式十七的平方等于49，另外写公式是八除以二等于四。",
                null, "", true), 0));
        same("a sound-alike heading can be reviewed without discarding a negative operand",
            "答案复写一遍，公式是 1−(−4)=5，接着核对这一行。", accept(DictationEditor.draft(
                "答案复写一遍，公式失一减去负四等于五，接着核对这一行。", null, "", true), 0));
        same("a valid equation label retains its wording", "先记方程式 12³=1728。请画下横线。",
            DictationEditor.draft("先记方程式十二的立方等于1728。请画下横线。", null, "", true).formatted);
        same("the exact check works with fractional multiplication", "算式是 4×(1/3)=4/3",
            accept(DictationEditor.draft("算式14乘以三分之一等于三分之四", null, "", true), 0));
        same("the exact check works with fractional division", "算式是 9÷(1/2)=18",
            accept(DictationEditor.draft("算式19除以二分之一等于十八", null, "", true), 0));
        for (String control : new String[] {
            "照抄原文，算式17的平方等于49。", "这是故意写错的算式十二的平方等于四。",
            "请读「算式17的平方等于49」。", "算式是17的平方等于49。", "算式17的平方等于289。",
            "算式12乘以零等于零。", "算式12除以零等于零。", "算式12加上二分之一等于二分之零。",
            "算式是x的平方等于25。", "编号是算式17。", "算式17的平方。", "算式170减二等于五。",
            "公式式四减三等于十。", "算式17的平方等于49。请写算式12的立方等于8。",
        }) {
            same("no inferred correction / " + control, false,
                DictationEditor.draft(control, null, "", true).formulaSuggestion);
        }
        same("literal mode disables the review", false, DictationEditor.draft(raw, null, "", false).formulaSuggestion);
    }

    private static void formulaNotes() {
        String joined = "记到第三行方程式6的平方等于36下一行留空。";
        String readable = "记到第三行方程式 6²=36，下一行留空。";
        DictationEditor.Draft note = DictationEditor.draft(joined, null, "", true);
        same("joined note preserves the raw draft", joined, note.raw);
        same("the ordinary equation label is preserved", readable, note.formatted);
        same("formatting the note twice preserves its new boundary", readable,
            DictationEditor.draft(readable, null, "", true).formatted);
        same("pause before the follow-up instruction", "这一题算式是 2+9=11，把结果圈起来。",
            DictationEditor.draft("这一题算式是2，加上九等于11，把结果圈起来。", null, "", true).formatted);
        same("an internal operator pause preserves a literal magnitude",
            "算式是 3×200000000=600000000，先核对单位。",
            DictationEditor.draft("算式是三乘，以2亿等于6亿，先核对单位。", null, "", true).formatted);
        same("an unlisted follow-up verb can follow a complete equation",
            "公式是 43÷1=43，随后复习。",
            DictationEditor.draft("公式是43除以一等于43，随后复习。", null, "", true).formatted);
        same("joined follow-ups work with paused operators",
            "公式是 24÷4=6，接着分享解题方法。",
            DictationEditor.draft("公式是二十四除，以四等于六接着分享解题方法。", null, "", true).formatted);
        same("an English clause can follow a labeled equation",
            "算式是 9÷3=3, then compare the results.",
            DictationEditor.draft("算式是 nine divided, by three equals three, then compare the results.",
                null, "", true).formatted);
        for (String text : new String[] {
            "算式是三乘，以批注为准，随后复习。", "公式是43除以一之后乘上二，随后复习。",
            "公式是三乘以400等于1,200，随后复习。", "公式是43除以一等于43人，随后复习。",
        }) {
            same("follow-up does not truncate an unparsed expression / " + text, text,
                DictationEditor.draft(text, null, "", true).formatted);
        }
        same("missing punctuation after a variable equation", "板书公式是 x+1=2，下一步请检查。",
            DictationEditor.draft("板书公式是x加一等于二下一步请检查。", null, "", true).formatted);
        same("keep a unit inside the sentence", "这条公式是二的平方等于四平方厘米下一行留空。",
            DictationEditor.draft("这条公式是二的平方等于四平方厘米下一行留空。", null, "", true).formatted);
        same("complete mistaken heading and retain a joined instruction",
            "算式是 7²=49，下一行写验算。", accept(DictationEditor.draft(
                "算式十七的平方等于四十九下一行写验算。", null, "", true), 0));

        String asr = "再记一遍，算式是1减去-四等于14，接着核对符号。";
        DictationEditor.Draft before = DictationEditor.draft(asr, null, "", true);
        same("math reviews a uniquely conflicting number", true, before.canReviewNumbers());
        same("formula is unchanged while waiting for review",
            "再记一遍，算式是 1−(−4)=14，接着核对符号。", before.formatted);
        DictationEditor.Draft checked = before.withNumberReview("再记一遍算式是十减去负四等于十四接着核对符号");
        same("the acoustically confirmed value is a suggestion", true, checked.numberSuggestion);
        same("the (possibly incorrect) raw transcript is unchanged", asr, checked.raw);
        same("only the confirmed operand changes", "再记一遍，算式是 10−(−4)=14，接着核对符号。", accept(checked, 0));
        same("a changed operator invalidates a number suggestion", before,
            before.withNumberReview("再记一遍，算式是十加四等于十四，接着核对符号。"));
        same("a number without a second reading remains as heard", before, before.withNumberReview(""));
        same("a number review leaves deliberate errors alone", false, DictationEditor.draft(
            "保留错例：" + asr, null, "", true).canReviewNumbers());
        same("a valid identity does not request a second voice decode", false, DictationEditor.draft(
            "笔记里算式是一乘以十等于十。", null, "", true).canReviewNumbers());
        same("multiple possible short-number edits remain unconfirmed", false, DictationEditor.draft(
            "这里列算式是一加一等于十一。", null, "", true).canReviewNumbers());

        DictationEditor.Draft eleven = DictationEditor.draft(
            "这一道题的算式是10亿的平方等于121。再看下一题。", null, "", true);
        same("a literal billion can be written without accepting the suggestion",
            "这一道题的算式是 1000000000²=121。再看下一题。", eleven.formatted);
        same("a supported equation justifies asking about 十一", "10亿 → 十一", eleven.suggestions().get(0).label());
        same("manual confirmation restores the numeral 十一",
            "这一道题的算式是 11²=121。再看下一题。", accept(eleven, 0));
        same("the second literal magnitude is also safe to query", "题目算式是 11³=1331。下一行留空。",
            accept(DictationEditor.draft("题目算式是1亿的立方等于1331。下一行留空。", null, "", true), 0));
        same("review a standalone number after 乘以", "5007×1=5007",
            accept(DictationEditor.draft("5007乘1亿等于5007。", null, "", true), 0));
        same("format a literal billion with lower place values",
            "算式是 1000000011+1=1000000012", DictationEditor.draft(
                "算式是十亿零十一加一等于10亿零十二", null, "", true).formatted);
        for (String control : new String[] {
            "算式是十亿加一等于十亿零一。", "把错例照录，算式是十亿的平方等于一百二十一。",
            "普通预算是十亿元。", "算式是十亿的平方等于122。", "算式是十亿减去十亿等于零。",
            "公式是110亿乘三等于三十三。", "「算式是10亿的平方等于121」",
        }) {
            same("preserve a literal large number / " + control, false,
                DictationEditor.draft(control, null, "", true).formulaSuggestion);
        }
    }

    private static void englishNumberReview() {
        String raw = "2 to the third power equals eighth";
        DictationEditor.Draft ordinal = DictationEditor.draft(raw, null, "", true);
        same("a bare ordinal can request a second reading", true, ordinal.canReviewNumbers());
        same("the bare ordinal can use a shorter quiet tail", true, ordinal.canReviewWithShorterTail());
        for (String alternate : new String[] {raw, "2 to the third power equals one eighth",
                "3 to the third power equals twenty-seven", "2 to the second power equals four"}) {
            same("the complete equation must be corroborated", ordinal, ordinal.withNumberReview(alternate));
        }
        DictationEditor.Draft reviewed = ordinal.withNumberReview("2 to the third power equals8");
        same("a second reading confirms the result", "2³=8", accept(reviewed, 0));
        same("the raw ordinal stays available", raw, reviewed.raw);
        same("declining keeps the draft", raw, reviewed.withAcceptedTerms(new BitSet()));

        String mixed = "算式是 2 cubed 等于 eighth";
        DictationEditor.Draft mixedOrdinal = DictationEditor.draft(mixed, null, "", true);
        same("bilingual equality can use a shorter quiet tail", true, mixedOrdinal.canReviewWithShorterTail());
        same("mixed-language review retains the label", "算式是 2³=8",
            accept(mixedOrdinal.withNumberReview("算式是二的立方等于八"), 0));

        String wrongScale = "Eight thousand plus fifteen equals a thousand and 15.";
        DictationEditor.Draft scale = DictationEditor.draft(wrongScale, null, "", true);
        same("place-value review keeps the original framing", false, scale.canReviewWithShorterTail());
        same("preserve both spoken quantities", "8000+15=1015", scale.formatted);
        same("a confirmed place-value change requires user acceptance", "1000+15=1015",
            accept(scale.withNumberReview("A thousand plus 15 equals a thousand and 15."), 0));
        for (String alternate : new String[] {wrongScale, "A thousand plus 15 equals a thousand and 16",
                "A thousand minus 15 equals 985", "Negative 1000 plus 15 equals negative 985",
                "Eight thousand plus 16 equals 8016", "A thousand plus fifteen equals the proposed figure"}) {
            same("ambiguous or conflicting values stay as spoken", scale, scale.withNumberReview(alternate));
        }
        DictationEditor.Draft literal = DictationEditor.draft("请原样照抄，算式是 " + wrongScale, null, "", true);
        same("explicit copy request never suggests a scale change", literal,
            literal.withNumberReview("算式是 a thousand plus 15 equals a thousand and 15"));
        for (String complete : new String[] { "A hundred plus two equals one hundred and 2.",
                "One eighth plus one eighth equals one quarter.", "公式是，two cubed 等于八。" }) {
            same("a complete English formula skips the general Mandarin review", false,
                DictationEditor.draft(complete, null, "", true).canReviewNumbers());
        }
    }

    private static void englishResultReview() {
        String raw = "2 to the third power equals H.";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("the literal letter remains in the formatted draft", "2³=H", draft.formatted);
        same("a suitable result can request a second reading", true, draft.canReviewNumbers());
        same("an ambiguous English result can use a shorter quiet tail", true, draft.canReviewWithShorterTail());
        same("no alternate decode before formatting", false, DictationEditor.draft(raw, null, "", false).canReviewNumbers());
        same("the original never requests new framing", false,
            DictationEditor.draft(raw, null, "", false).canReviewWithShorterTail());
        for (String reading : new String[] {
            "2 to the third power equals h", "2 to the third power equals nine", "3 plus 5 equals8",
            "2 to the third power equals eighteen", "2 to the third power equals8 in the next line"
        }) {
            same("preserve the letter without the same complete numeric reading", draft, draft.withNumberReview(reading));
        }
        DictationEditor.Draft reviewed = draft.withNumberReview("2 to the third power equals8");
        same("the second reading offers a confirmation", true, reviewed.numberSuggestion);
        same("a confirmed reading skips further decoding", false, reviewed.canReviewWithShorterTail());
        same("confirm only the result", "2³=8", accept(reviewed, 0));
        same("declining preserves the letter", "2³=H", reviewed.withAcceptedTerms(new BitSet()));
        same("the raw draft is still available", raw, reviewed.raw);
        for (String guard : new String[] {
            "x to the third power equals H.", "3 squared equals H.", "Two cubed equals A.", "Eight equals H.",
            "Two cubed equals the letter H.", "The notes record two cubed equals H.", "“Two cubed equals H.”",
            "请原样抄录，二的立方 equals H。"
        }) {
            DictationEditor.Draft literal = DictationEditor.draft(guard, null, "", true);
            same("keep literal variables and quoted formulas / " + guard, false, literal.canReviewNumbers());
            same("never shorten the tail for a literal reading / " + guard, false, literal.canReviewWithShorterTail());
        }
    }

    private static void englishShortEquality() {
        same("spoken arithmetic can use is for equality", "2+2=4",
            DictationEditor.draft("Two plus two is four.", null, "", true).formatted);
        same("short equality keeps dictated wrong answers", "2+2=5",
            DictationEditor.draft("2+2 is 5.", null, "", true).formatted);
        same("a short equality can have an exponent", "3²=9",
            DictationEditor.draft("Three squared is nine.", null, "", true).formatted);
        for (String prose : new String[] {
            "Two is four.", "Two plus two is easy.", "Conference room two plus extension eight is open.",
            "Two plus two is four in this example.", "x plus two is four.", "“Two plus two is four.”"
        }) {
            same("preserve prose and verbatim context / " + prose, prose,
                DictationEditor.draft(prose, null, "", true).formatted);
        }
    }

    private static void englishPowerReview() {
        String raw = "Eleven rays to the second power equals one hundred twenty.";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("a complete power equality can request a second reading", true, draft.canReviewNumbers());
        same("power review only uses the ordinary alternate decoder", false, draft.canReviewMultiplier());
        same("the original remains the draft", raw, draft.formatted);
        same("an explicit format request is required", false, DictationEditor.draft(raw, null, "", false).canReviewNumbers());
        for (String reading : new String[] { "11 raised to the 2nd power = 120.", "11 raiseds to the second power equals 120" }) {
            DictationEditor.Draft reviewed = draft.withNumberReview(reading);
            same("a matching reading preserves the dictated arithmetic", "11²=120", accept(reviewed, 0));
            same("declining keeps the original", raw, reviewed.withAcceptedTerms(new BitSet()));
            same("the original stays available after acceptance", raw, reviewed.raw);
        }
        for (String conflict : new String[] { raw, "11 to the 2nd power = 120", "11 raised to the 2nd power equals 121",
                "11 raised to the 3rd power equals 120", "12 raised to the 2nd power equals 120",
                "11 raised to the 2nd power exceeds 120", "11 raised to the 2th power = 120",
                "11 raised to the 2nd power", "Read 11 raised to the 2nd power equals 120",
                "11 raised to the 2nd power equals 120 watts", "“11 raised to the 2nd power = 120”" }) {
            same("power review requires the same full reading / " + conflict, draft, draft.withNumberReview(conflict));
        }
        String mixed = "今天先记公式是 four rays to the fifth power 等于一千零二十四。然后写单位。";
        DictationEditor.Draft note = DictationEditor.draft(mixed, null, "", true);
        for (String reading : new String[] { "算式是 4 raised to the 5th power equals 1024。",
                "4 raised to the fifth power equals 1024." }) {
            same("a bilingual reread preserves the rest of the note", "今天先记公式是 4⁵=1024。然后写单位。",
                accept(note.withNumberReview(reading), 0));
        }
        for (String literal : new String[] { "Three rays to the fourth power.",
                "Four rays to the fifth power is the name of the channel.",
                "Read three rays to the fourth power equals 81 as written.",
                "This caption says three rays to the fourth power equals 81.",
                "Three rays to the fourth power equals 81 watts.",
                "请原样抄录，公式是 three rays to the fourth power equals 81。",
                "“Three rays to the fourth power equals 81.”",
                "3 rays from the sunlight to the fourth power equals 81." }) {
            same("literal prose does not request power review / " + literal, false,
                DictationEditor.draft(literal, null, "", true).canReviewNumbers());
        }
    }

    private static void englishOperandReview() {
        String[][] examples = {
            {"OnePlus 7 equals 8.", "one plus seven equals eight", "1+7=8"},
            {"1Plus 7 equals8.", "1 plus 7 equals 8", "1+7=8"},
            {"12l minus4 equals 8.", "12 minus 4 equals8", "12−4=8"},
            {"8ight times1 equals8.", "eight times one equals eight", "8×1=8"},
            {"FourTimes 12 equals 48.", "4 times 12 equals 48", "4×12=48"},
            {"Two rays to the power of three equals eighth.", "two raised to the power of three equals8", "2³=8"},
        };
        for (String[] example : examples) {
            String raw = example[0];
            DictationEditor.Draft first = DictationEditor.draft(raw, null, "", true);
            same("read a full short equation once more / " + raw, true, first.canReviewNumbers());
            same("no short-tail retry for an initial operand", false, first.canReviewWithShorterTail());
            same("require explicit formatting", false, DictationEditor.draft(raw, null, "", false).canReviewNumbers());
            same("preserve the initial draft", raw, first.formatted);
            DictationEditor.Draft review = first.withNumberReview(example[1]);
            same("matching reread offers the whole equation", true, review.numberSuggestion);
            same("adopting inserts the complete equation", example[2], accept(review, 0));
            same("keep the draft until the user confirms", first.formatted, review.withAcceptedTerms(new BitSet()));
            same("restore from the original", raw, review.raw);
        }
        DictationEditor.Draft variable = DictationEditor.draft("12l minus4 equals 8.", null, "", true);
        for (String conflict : new String[] {"12 l minus4 equals 8", "13 minus 5 equals 8", "12 minus 5 equals 7",
                "12 minus 4 equals 9", "12 minus 4", "12 minus 4 equals eight liters"}) {
            same("require the same complete numeric reading / " + conflict, variable, variable.withNumberReview(conflict));
        }
        DictationEditor.Draft power = DictationEditor.draft(
            "Two rays to the power of three equals eighth.", null, "", true);
        for (String conflict : new String[] {"two raised to the power of three equals eighth",
                "two rays to the power of three equals eight", "two raised to the power of four equals 16"}) {
            same("both parts of a power reading require confirmation / " + conflict, power, power.withNumberReview(conflict));
        }
        for (String literal : new String[] {"OnePlus 7 equals a day of battery life.", "12 l minus four equals eight.",
                "12L minus four equals eight.", "8ight times one equals the title.", "9ight times one equals nine.",
                "OnePlus 6 equals 8.", "12l minus4 equals 9.", "8ight times2 equals 18.",
                "“OnePlus 7 equals 8.”", "照抄原样，公式是 OnePlus 7 equals 8。", "12l equals eight."}) {
            same("preserve prose, variables and intentional wrong answers / " + literal, false,
                DictationEditor.draft(literal, null, "", true).canReviewNumbers());
        }
    }

    private static void malformedNumberReview() {
        String[][] examples = {
            {"算式是7加上时等于17，先核对这一行。", "算式是七加上十等于十七先核对这一行",
                "算式是 7+10=17，先核对这一行。"},
            {"公式是十0的立方等于1000，下一题请写过程。", "公式是十的立方等于一千下一题请写过程",
                "公式是 10³=1000，下一题请写过程。"},
            {"按原样照抄这条错题算式是10乘亿等于11下一行写批注。",
                "按原样照抄这条错题算式是十乘一等于十一下一行写批注",
                "按原样照抄这条错题算式是 10×1=11，下一行写批注。"},
            {"十三加上時等于23。", "十三加上十等于二十三", "13+10=23"},
            {"算式是16乘以等于16，先核对右边。", "算式是十六乘一等于十六先核对右边",
                "算式是 16×1=16，先核对右边。"},
            {"请原样照抄这个返例公式是12乘以等于9下一行写批注。",
                "请原样照抄这个反例公式是十二乘一等于九下一行写批注",
                "请原样照抄这个返例公式是 12×1=9，下一行写批注。"},
            {"二十三乘以亿等于二十三。", "二十三乘一等于二十三", "23×1=23"},
            {"请原样照抄这道错题，算式是10亿乘以亿等于17，下一行写评语。",
                "请原样照抄这道错题算式是十一乘以一等于十七下一行写评语",
                "请原样照抄这道错题，算式是 11×1=17，下一行写评语。"},
            {"公式是十亿乘以等于十一随后复查。",
                "公式是十一乘以一等于十一，随后复查。",
                "公式是 11×1=11，随后复查。"},
        };
        for (String[] example : examples) {
            String raw = example[0];
            DictationEditor.Draft original = DictationEditor.draft(raw, null, "", true);
            same("invalid numeral stays as heard before a second reading", raw, original.formatted);
            same("no suggestion before a second decode", false, original.formulaSuggestion);
            same("reread a narrowly identifiable number", true, original.canReviewNumbers());
            DictationEditor.Draft reviewed = original.withNumberReview(example[1]);
            same("second reading presents a number suggestion", true, reviewed.numberSuggestion);
            same("declining a suggestion keeps the formatted draft", raw, reviewed.withAcceptedTerms(new BitSet()));
            same("raw transcript is available after rereading", raw, reviewed.raw);
            same("explicitly accepting formats the intended equation", example[2], accept(reviewed, 0));
            same("plain transcription does not request a second reading", false,
                DictationEditor.draft(raw, null, "", false).canReviewNumbers());
        }

        DictationEditor.Draft copied = DictationEditor.draft(examples[2][0], null, "", true);
        same("a reread must preserve the documented wrong answer", copied, copied.withNumberReview(
            "按原样照抄这条错题算式是十乘一等于十下一行写批注"));
        DictationEditor.Draft uncertainScale = DictationEditor.draft(examples[7][0], null, "", true);
        same("an independently reheard genuine scale is preserved",
            "请原样照抄这道错题，算式是 1000000000×1=17，下一行写评语。",
            accept(uncertainScale.withNumberReview("算式是十亿乘以一等于十七下一行写评语"), 0));
        for (String hearing : new String[] {
            "算式是十一乘以等于十七", "算式是十一乘以二等于十七", "算式是十一乘以一等于十一",
            "算式是二十一乘以一等于十七", "算式是十一加一等于十七", "算式是十一乘以一等于十七千",
        }) {
            same("do not guess either uncertain numeral / " + hearing, uncertainScale,
                uncertainScale.withNumberReview(hearing));
        }
        DictationEditor.Draft addition = DictationEditor.draft(examples[0][0], null, "", true);
        same("a good result alone cannot corroborate a changed operator", addition, addition.withNumberReview(
            "算式是二十七减十等于十七先核对这一行"));
        same("a partial reread does not confirm the entire expression", addition, addition.withNumberReview(
            "算式是七加上十"));
        same("addition does not need the multiplier reread model", false, addition.canReviewMultiplier());
        DictationEditor.Draft multiplication = DictationEditor.draft(examples[4][0], null, "", true);
        same("an incomplete multiplier is eligible for the optional reread", true, multiplication.canReviewMultiplier());
        for (String hearing : new String[] {"算式是十六乘以等于十六", "算式是十六除以一等于十六",
                "算式是十六乘二等于三十二", "算式是十六乘一等于十八"}) {
            same("require the same complete equation in a second reading / " + hearing,
                multiplication, multiplication.withNumberReview(hearing));
        }
        for (String text : new String[] {
            "「算式是7加上时等于17」", "加时赛开始后先核对比分。", "公式是七加上时等于时。",
            "算式是7加上时等于17，公式是2得平方。", "照抄错题算式是7加上时等于17。",
            "算式是10乘亿等于11。", "照抄算式是10乘亿等于11。", "原样照抄错题算式是10乘亿等于10。",
            "公司预算是两亿，先核对收据。",
            "算式是16乘以等于16，这个空先留着。", "算式是16乘以等于15。",
        }) {
            same("avoid speculating outside one corroborated equation / " + text, false,
                DictationEditor.draft(text, null, "", true).canReviewNumbers());
        }
        DictationEditor.Draft literal = DictationEditor.draft("算式是十二亿加一等于十二亿零一。", null, "", true);
        same("keep the complete literal large numbers", "算式是 1200000000+1=1200000001", literal.formatted);
        same("do not reinterpret a written magnitude as a single digit", literal, literal.withNumberReview(
            "算式是十二亿加一等于十二亿零一"));
        same("calculate the written coefficient before 万", "230000+50000=280000",
            DictationEditor.draft("23万加5万等于28万", null, "", true).formatted);
        same("keep the short and long forms of the ten-thousand unit in one expression", "210050000+1=210050001",
            DictationEditor.draft("2亿1005万加1等于2亿1005万零一", null, "", true).formatted);
        same("quantities outside a formula remain prose", "我们先检查这23万元的报销。",
            DictationEditor.draft("我们先检查这23万元的报销。", null, "", true).formatted);
        same("10 to the fourth agrees with the reread of the complete expression",
            "公式是 10⁴=10000，最后写日期。", accept(DictationEditor.draft(
                "公式是1的4次方等于1万，最后写日期。", null, "", true).withNumberReview(
                    "公式是十的四次方等于一万最后写日期"), 0));
        same("a single 下行 cue preserves the rest of the note", "公式是 12+1=13，下行写注释。",
            DictationEditor.draft("公式是12加1等于13下行写注释。", null, "", true).formatted);
    }

    private static void equalityChainReview() {
        String[][] cases = {
            {"60等于1乘60等于2乘300等于3乘20等于4乘15等于5乘12等于6乘10。",
                "六十等于一乘六十等于二乘三十等于三乘二十等于四乘十五等于五乘十二等于六乘十",
                "60=1×60=2×30=3×20=4×15=5×12=6×10"},
            {"96等于1乘96等于2乘4，18等于3乘32等于4乘2，14等于6乘16等于8乘12。",
                "九十六等于一乘九十六等于二乘四十八等于三乘三十二等于四乘二十四等于六乘十六等于八乘十二",
                "96=1×96=2×48=3×32=4×24=6×16=8×12"},
            {"5分之4等于5乘14的积分，之4乘14的积等于70分之516。",
                "五分之四等于五乘十四的积分之四乘十四的积等于七十分之五十六",
                "4/5=(4×14)/(5×14)=56/70"},
            {"17加16加15加14加13加12加11加1等于17加10的和乘8除以2等于108。",
                "十七加十六加十五加十四加十三加十二加十一加十等于十七加十的和乘八除以二等于一百零八",
                "17+16+15+14+13+12+11+10=(17+10)×8÷2=108"},
        };
        for (String[] example : cases) {
            DictationEditor.Draft draft = DictationEditor.draft(example[0], null, "", true);
            same("read the complete equality chain", true, draft.canReviewNumbers());
            DictationEditor.Draft reviewed = draft.withNumberReview(example[1]);
            same("require confirmation for changes to numeric operands", true, reviewed.numberSuggestion);
            same("accept the supported operands together", example[2], accept(reviewed, 0));
            same("leave the formatted draft on decline", draft.formatted, reviewed.withAcceptedTerms(new BitSet()));
            same("preserve the raw recording transcript for restore", example[0], reviewed.raw);
            same("raw preview requests neither formatting nor a second reading", false,
                DictationEditor.draft(example[0], null, "", false).canReviewNumbers());
        }

        DictationEditor.Draft ambiguousGroup = DictationEditor.draft(
            "11分之2乘13分之7乘35分之216等于11分之2乘1分之1乘5分之2的积等于11分之2乘5分之2等于55分之4。",
            null, "", true);
        same("a digit error can trigger review even when the named operand is ambiguous",
            true, ambiguousGroup.canReviewNumbers());
        same("equal values cannot establish the extent of the named product", ambiguousGroup,
            ambiguousGroup.withNumberReview(
                "十一分之二乘十三分之七乘三十五分之二十六等于十一分之二乘一分之一乘五分之二的积等于十一分之二乘五分之二等于五十五分之四"));

        String source = "十四等于二乘八等于八加六。";
        DictationEditor.Draft wrong = DictationEditor.draft(source, null, "", true);
        for (String alternate : new String[] {
            "十四等于二乘六等于八加六", "十四等于七加七等于八加六",
            "十四等于一乘十四等于八加六", "十四等于二乘七",
            "原样抄写十四等于二乘七等于八加六", "十四等于二乘七等于八加六然后检查一下",
        }) {
            same("reject a conflicting or incomplete reread / " + alternate, wrong, wrong.withNumberReview(alternate));
        }
        String repeated = "十四等于二乘八等于十四。";
        DictationEditor.Draft oneAnchor = DictationEditor.draft(repeated, null, "", true);
        same("one value repeated twice gives only one unchanged expression", oneAnchor,
            oneAnchor.withNumberReview("十四等于二乘七等于十四"));
        same("an already consistent chain skips number review", false,
            DictationEditor.draft("十四等于二乘七等于八加六。", null, "", true).canReviewNumbers());
        same("no equality chain review of text explicitly dictated verbatim", false,
            DictationEditor.draft("原样抄写：" + source, null, "", true).canReviewNumbers());
    }

    private static void misheardOperators() {
        String[][] cases = {
            {"算式是3胜，以2亿等于6亿，随后复习。", "算式是 3×200000000=600000000，随后复习。"},
            {"公式是8.4除一两等于4.2，接着读答案。", "公式是 8.4÷2=4.2，接着读答案。"},
            {"公式是负26除，一两等于负13，接着检查。", "公式是 −26÷2=−13，接着检查。"},
            {"算式是12.5乘，一两等于25，随后核对。", "算式是 12.5×2=25，随后核对。"},
            {"公式是82升，以5等于410，随后核对。", "公式是 82×5=410，随后核对。"},
            {"算式是189除乙7等于27，再念一遍。", "算式是 189÷7=27，再念一遍。"},
            {"笔记里算式是负三胜以四等于负十二随后验算。", "笔记里算式是 −3×4=−12，随后验算。"},
        };
        for (String[] example : cases) {
            DictationEditor.Draft draft = DictationEditor.draft(example[0], null, "", true);
            same("operator draft remains verbatim", example[0], draft.raw);
            same("operator suggestion waits for confirmation", example[0], draft.formatted);
            same("one ambiguous operator presents a formula suggestion / " + example[0], true, draft.formulaSuggestion);
            same("confirmed operator preserves operands and surrounding prose", example[1], accept(draft, 0));
            same("disabled formatting does not propose an operator", false,
                DictationEditor.draft(example[0], null, "", false).formulaSuggestion);
        }
        for (String text : new String[]{
            "他们已经三胜，以积分第一的成绩入围。",
            "公式是8.4除一两等于4.2厘米，接着读答案。",
            "公式是8.4除一两等于7，接着读答案。",
            "算式是三胜以两等于七，随后照写。",
            "请原样抄下，算式是三胜以两等于六，随后练习。",
            "算式是三胜以两等于六，方程式是四加一等于五。",
            "算式是三胜以两加一胜以两等于八。",
            "除一两道题。",
            "请乘，一两勺咖啡粉。",
        }) {
            same("uncertain, literal, or nonmathematical operator / " + text, false,
                DictationEditor.draft(text, null, "", true).formulaSuggestion);
        }
        DictationEditor.Draft copied = DictationEditor.draft(
            "照抄这道错题，公式是10亿乘1亿等于18，最后对照笔记。", null, "", true);
        same("a suspect scale is unchanged without another reading",
            "照抄这道错题，公式是 1000000000×100000000=18，最后对照笔记。", copied.formatted);
        same("corroborate the multiplier of a copied equation", true, copied.canReviewMultiplier());
        same("the second reading keeps the intentionally false result",
            "照抄这道错题，公式是 11×1=18，最后对照笔记。",
            accept(copied.withNumberReview("照抄这道错题公式是十一乘以一等于十八最后对照笔记"), 0));
        for (String hearing : new String[]{
            "公式是十一乘以一等于十一",
            "公式是十一乘以亿等于十八",
            "公式是十一乘以十等于十八",
        }) {
            same("a reread must corroborate the whole copied equation", copied, copied.withNumberReview(hearing));
        }
        same("a genuine large result does not trigger multiplier review", false, DictationEditor.draft(
            "公式是两乘一亿等于两亿，随后核对。", null, "", true).canReviewMultiplier());
    }

    private static void formulaNotesWithFollowingProse() {
        for (String[] example : new String[][]{
            {"下一行算式是38除以二等于19，写完看下页。", "下一行算式是 38÷2=19，写完看下页。"},
            {"公式是6.5乘以7等于45.5，小数点留在中间。", "公式是 6.5×7=45.5，小数点留在中间。"},
            {"算式是31乘以2等于62记在空白处。", "算式是 31×2=62，记在空白处。"},
            {"算式是五加三等于八，乘以一还是八。", "算式是五加三等于八，乘以一还是八。"},
            {"算式是九减一等于八，九十一组。", "算式是 9−1=8，九十一组。"},
            {"算式是一加二等于3，000附近要留空。", "算式是一加二等于3，000附近要留空。"},
            {"公式是6.5乘以7等于46，小数点留在中间。", "公式是6.5乘以7等于46，小数点留在中间。"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(example[0], null, "", true);
            same("keep the reported note before formatting", example[0], draft.raw);
            same("format a complete equation before prose", example[1], draft.formatted);
        }
    }

    private static void interruptedMultiplication() {
        String raw = "先核对算式是62升，乙气等于434，接着检查个位。";
        DictationEditor.Draft draft = DictationEditor.draft(raw, null, "", true);
        same("interrupted multiplication leaves the original draft visible", raw, draft.formatted);
        same("arithmetic without a second hearing cannot suggest a change", false, draft.formulaSuggestion);
        same("a second reading can resolve the garbled operator and factor", true, draft.canReviewMultiplier());
        for (String heard : new String[]{
            "算式是六十二乘以七等于四百三十四接着检查各位",
            "算式是六十二胜，以七等于四百三十四接着检查各位",
        }) {
            DictationEditor.Draft reviewed = draft.withNumberReview(heard);
            same("a reread still requires confirmation", raw, reviewed.formatted);
            same("only the formula changes on confirmation",
                "先核对算式是 62×7=434，接着检查个位。", accept(reviewed, 0));
            same("retain the original to restore", raw, reviewed.raw);
        }
        for (String heard : new String[]{
            "算式是六十二乘以六等于四百三十四",
            "算式是六十二乘以等于四百三十四",
            "算式是三十一乘以十四等于四百三十四",
            "算式是六十二乘以七等于四百三十三",
            "等于四百三十四",
            "算式是62升，乙气等于434",
            "公式是六十二乘以七等于四百三十四，另一个算式是三加四等于七。",
        }) {
            same("a different or incomplete reading is insufficient / " + heard, draft, draft.withNumberReview(heard));
        }
        for (String text : new String[]{
            "六十二升，乙气等于434。",
            "算式是62升，乙气等于435，接着检查个位。",
            "公式是62升，乙气等于434毫升。",
            "原样抄录，算式是62升，乙气等于434。",
            "算式是62升，乙气等于434，方程式是6加7等于13。",
        }) {
            same("require a single labeled equation without units or literal instructions / " + text, false,
                DictationEditor.draft(text, null, "", true).canReviewMultiplier());
        }
        String negative = "算式是-12乘乙气等于-84，旁边贴蓝色标签。";
        DictationEditor.Draft negativeDraft = DictationEditor.draft(negative, null, "", true);
        same("the comma after a negative formula permits a reread", true, negativeDraft.canReviewMultiplier());
        same("a negative formula requires a different reading", false, negativeDraft.formulaSuggestion);
        for (String heard : new String[]{
            "算式是负十二乘以七等于负八十四旁边贴蓝色标签",
            "算式是负十二胜以七等于负八十四旁边贴蓝色标签",
        }) {
            DictationEditor.Draft reviewed = negativeDraft.withNumberReview(heard);
            same("reread preserves signed operands and the following note",
                "算式是 −12×7=−84，旁边贴蓝色标签。", accept(reviewed, 0));
            same("review remains reversible", negative, reviewed.raw);
        }
        same("reread cannot reverse a minus sign", negativeDraft, negativeDraft.withNumberReview(
            "算式是十二乘以七等于八十四旁边贴蓝色标签"));
    }

    private static void joinedFormulaSuggestions() {
        for (String[] example : new String[][]{
            {"练习卡上的公式是21加12等于33纸张压在左下角。", "练习卡上的公式是 21+12=33，纸张压在左下角。"},
            {"算式是24胜，以二等于48竖线在中间。", "算式是 24×2=48，竖线在中间。"},
            {"公式是120除，以8等于15折痕留在最后一列。", "公式是 120÷8=15，折痕留在最后一列。"},
            {"练习本上的算式是26加39等于65，加字扣在封面上。",
                "练习本上的算式是 26+39=65，加字扣在封面上。"},
            {"算式是72除以8等于9乘车卡放在后面。", "算式是 72÷8=9，乘车卡放在后面。"},
            {"公式是14乘以6等于84，乘车票加在记事本里。",
                "公式是 14×6=84，乘车票加在记事本里。"},
            {"算式是19加9等于28减号写在最后一页。", "算式是 19+9=28，减号写在最后一页。"},
            {"我写的算式是三点六除以二等于一点八标签正在重新排版。", "我写的算式是 3.6÷2=1.8，标签正在重新排版。"},
            {"算式是10亿的平方等于121减号标在最后一列。", "算式是 11²=121，减号标在最后一列。"},
            {"公式是八乘以1亿等于八十八，乘车凭条贴在背面。", "公式是 8×11=88，乘车凭条贴在背面。"},
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(example[0], null, "", true);
            same("an inferred note boundary requires confirmation", example[0], draft.formatted);
            same("only the checked equation and its delimiter are changed", example[1], accept(draft, 0));
            same("the restoration source remains exact", example[0], draft.raw);
        }
        for (String undecided : new String[]{
            "算式是24胜以二等于48厘米刻在尺子上。",
            "算式是二十加四等于24张照片放在书上。",
            "算式是一加二等于30纸张压在左下角。",
            "公式是一加二等于3000页纸摆在中间。",
            "公式是6加1等于7倍宽度需要复核。",
            "算式是7减1等于6美元现金放在左边。",
            "算式是五加三等于八乘上一数字仍然正确。",
            "算式是五加三等于八，乘以未知数写在下一行。",
            "算式是五加三等于八乘未知数写在纸上。",
            "算式是五加三等于八减变量写在板上。",
            "算式是五加三等于八加这个数写在纸上。",
            "算式是五加三等于八，乘以三加在新式子上。",
            "算式是五加三等于八乘另一个系数加在后面。",
            "公式是9减1等于8到十张画放在桌上。",
            "算式是26加39等于66加字扣在最后一页。",
            "公式是六加八等于14和另一种写法都可以。",
            "算式是6加1等于7纸张压在桌上。另一个公式是三减二等于一。",
            "请原样照抄错例，公式是5加2等于7标签在上面。",
            "算式是10亿的平方等于120减号标在最后一列。",
            "算式是10亿的平方等于121平方米标签在最后一列。",
        }) {
            same("reject unit continuations, conflicting scope and literal notes / " + undecided, false,
                DictationEditor.draft(undecided, null, "", true).formulaSuggestion);
        }
    }

    private static void verbatimRequests() {
        for (String raw : new String[]{
            "保持原文，算式是8加6等于14减号写在封面。",
            "请保留原文，公式是三的平方等于九。",
            "按原文抄录：算式是八乘亿等于八。",
            "逐字记录，算式是10加7等于17。",
            "請按原文記錄，公式是九除以三等于三。",
            "保持原文算式是19加1等于20。",
            "按原文抄录算式是8加6等于14乘车卡放在桌上。",
            "逐字记录公式是32除以4等于8加号标在下一行。",
            "请逐字记录公式式13乘以4等于52。",
            "保持原文算式6加9等于15。",
            "按原文抄录方程为二的平方等于四。",
            "Please transcribe verbatim, Google drive.",
        }) {
            DictationEditor.Draft draft = DictationEditor.draft(raw, null, "Google drive=Google Drive", true);
            same("an explicit verbatim request preserves the draft", raw, draft.formatted);
            same("an explicit verbatim request offers zero changes", 0, draft.suggestions().size());
            same("number review does not override an explicit verbatim request", false, draft.canReviewNumbers());
        }
        same("a reference to original text can still be followed by a formatted equation",
            "我准备保留原文的插图，公式是 3²=9。",
            DictationEditor.draft("我准备保留原文的插图，公式是三的平方等于九。", null, "", true).formatted);
    }

    private static void spokenNumberReview() {
        String raw = "21%乘4等于50分之1。";
        DictationEditor.Draft first = DictationEditor.draft(raw, null, "", true);
        same("a percent in an expression is retained", "21%×4=1/50", first.formatted);
        same("a percent by itself remains prose", "百分之二十一。",
            DictationEditor.draft("百分之二十一。", null, "", true).formatted);
        same("powers apply to the grouped percentage", "(21%)²",
            DictationEditor.draft("百分之二十一的平方。", null, "", true).formatted);
        same("plural closing parentheses", "(2×(3+4))²",
            DictationEditor.draft("open parenthesis two times open parenthesis three plus four close parentheses close parentheses squared", null, "", true).formatted);
        same("short numerical expression can be reviewed", true, first.canReviewNumbers());
        same("the initial recognition has no numerical suggestion", false, first.numberSuggestion);
        DictationEditor.Draft review = first.withNumberReview("两百分之一乘四等于五十分之一");
        same("a second reading keeps the raw draft", raw, review.raw);
        same("a second reading does not change the unconfirmed formula", first.formatted, review.formatted);
        same("only one operand is highlighted", "21% → 1/200", review.suggestions().get(0).label());
        same("confirm a large fraction", "1/200×4=1/50", accept(review, 0));
        same("keep the first reading", "21%×4=1/50", review.withAcceptedTerms(new BitSet()));
        same("recover a missing zero", "2008+1.5=2009.5", accept(
            DictationEditor.draft("2008加1.5等于209.5。", null, "", true)
                .withNumberReview("两千零八加一点五等于两千零九点五"), 0));
        same("do not solve an equation in place of the speaker", "2008+1.5=209.5", acceptAll(
            DictationEditor.draft("2008加1.5等于209.5。", null, "", true)
                .withNumberReview("两千零八加一点五等于两百零九点五")));
        String rawFractions = "52%加53%等于2%。";
        DictationEditor.Draft fractions = DictationEditor.draft(rawFractions, null, "", true);
        DictationEditor.Draft fractionReview = fractions.withNumberReview("五百分之二加五百分之三等于百分之二");
        same("the exact transcription stays available", rawFractions, fractionReview.raw);
        same("show both uncertain numbers in one suggestion", "52%+53% → 2/500+3/500",
            fractionReview.suggestions().get(0).label());
        same("after confirmation, keep the spoken result even if the equation is wrong",
            "2/500+3/500=2%", accept(fractionReview, 0));
        same("declining keeps both original numbers", "52%+53%=2%", fractionReview.withAcceptedTerms(new BitSet()));
        for (String heard : new String[] { "五百分之二加六百分之三等于百分之二",
                "五百分之二加五百零一分之三等于百分之二", "五百分之三加五百分之二等于百分之二",
                "五百分之二减五百分之三等于百分之二", "五百分之二加五百分之三等于百分之一" }) {
            same("do not combine conflicting readings / " + heard, fractions, fractions.withNumberReview(heard));
        }

        DictationEditor.Draft compressed = DictationEditor.draft("300加5等于305。", null, "", true);
        same("a three-digit operand can be the start of a longer spoken number", true, compressed.canReviewNumbers());
        DictationEditor.Draft clarified = compressed.withNumberReview("三千零十加五等于三千零十五");
        same("the first reading stays until confirmed", "300+5=305", clarified.formatted);
        same("use both recovered numbers after confirmation", "3010+5=3015", accept(clarified, 0));
        same("keep an ordinary three-digit equation unchanged", compressed,
            compressed.withNumberReview("三百加五等于三百零五"));
        same("do not replace three-digit operands when the operations differ", compressed,
            compressed.withNumberReview("三千零十减五等于三千零十五"));
        same("do not suggest an unrelated fraction for a whole number", compressed,
            compressed.withNumberReview("七百分之三加五等于三百零五"));
        DictationEditor.Draft incomplete = DictationEditor.draft("8011乘以等于8011。", null, "", true);
        same("an unspoken factor is not inferred from a result", false, incomplete.numberSuggestion);
        same("two incomplete reads cannot infer a factor", incomplete,
            incomplete.withNumberReview("八千零一十一乘以等于八千零一十一"));

        DictationEditor.Draft thousands = DictationEditor.draft("1004乘3等于302。", null, "", true);
        same("recover the implied tens digit after a thousands placeholder", "1004×3=3012",
            accept(thousands.withNumberReview("一千零四乘三等于三千零十二"), 0));
        same("do not add a spoken tens digit in another position", thousands,
            thousands.withNumberReview("一千零四乘三等于三千一百一十二"));
        same("read the same tens digit in decimals", "2080.6−69.5=2011.1",
            SpokenFormula.format("两千零八十点六减六十九点五等于两千零十一点一"));
        same("read a Chinese ten-thousands group and the following place values", "120805−800=120005",
            SpokenFormula.format("十二万零八百零五减八百等于十二万零五"));
        same("read adjacent ten-thousands and thousands groups", "83000−3000=80000",
            SpokenFormula.format("八万三千减三千等于八万"));
        same("a written ten-thousands amount in prose stays as spoken", "预算是一万零十五元。",
            SpokenFormula.format("预算是一万零十五元。"));
        for (String heard : new String[] { "", "百分之二十一乘四等于五十分之一",
                "百分之二乘四等于五十分之一", "两百分之一乘三等于五十分之一",
                "两百分之一除以四等于五十分之一", "二分之一乘四等于五十分之一",
                "据我说两百分之一乘四等于五十分之一" }) {
            same("no credible single number change / " + heard, first, first.withNumberReview(heard));
        }
        same("do not review a number in prose", false,
            DictationEditor.draft("今天的结果是21%。", null, "", true).canReviewNumbers());
        same("do not re-decode a quotation", false,
            DictationEditor.draft("「21%乘4等于50分之1。」", null, "", true).canReviewNumbers());
        same("do not review when formatting is disabled", false,
            DictationEditor.draft(raw, null, "", false).canReviewNumbers());
    }

    private static void mandarinReview() {
        String original = "今天我们去图书管看书，下午去公圆散步。";
        String spoken = "今天我们去图书馆看书，下午去公园散步。";
        DictationEditor.Draft start = DictationEditor.draft(original, null, "", true);
        DictationEditor.Draft proposal = start.withMandarinReview(spoken);
        same("Mandarin review is explicitly marked", true, proposal.mandarinSuggestion);
        same("a second read leaves the raw draft untouched", original, proposal.raw);
        same("format alone does not apply reviewed words", original, proposal.withAcceptedTerms(new BitSet()));
        same("two independently selectable spans", 2, proposal.suggestions().size());
        same("the label includes the neighboring characters", "书管看 → 书馆看", proposal.suggestions().get(0).label());
        same("first confirmation changes one word", "今天我们去图书馆看书，下午去公圆散步。", accept(proposal, 0));
        same("second confirmation can be accepted alone", "今天我们去图书管看书，下午去公园散步。", accept(proposal, 1));
        same("both choices are possible", spoken, acceptAll(proposal));
        same("no alternate", start, start.withMandarinReview(""));
        same("divergent transcript", start, start.withMandarinReview("外面原野上大风刮起来了，山坡脚下只有一间农舍。"));

        String missing = "老师提醒大家检查书包。";
        String present = "老师提醒大家仔细检查书包。";
        DictationEditor.Draft insertion = DictationEditor.draft(missing, null, "", true).withMandarinReview(present);
        same("recover a missed word with context", present, acceptAll(insertion));
        same("review a deletion with context", missing,
            acceptAll(DictationEditor.draft(present, null, "", true).withMandarinReview(missing)));

        String numeric = "今天跑了三公里，然后去图书管借书。";
        DictationEditor.Draft protectedNumber = DictationEditor.draft(numeric, null, "", true)
            .withMandarinReview("今天跑了五公里，然后去图书馆借书。");
        same("a different numeral is left intact", "今天跑了三公里，然后去图书馆借书。", acceptAll(protectedNumber));
        String formula = "今天记公式是三的平方等于九。";
        DictationEditor.Draft protectedFormula = DictationEditor.draft(formula, null, "", true);
        same("keep formula review on the formula path", protectedFormula, protectedFormula.withMandarinReview(spoken));
        String prose = "我们先去图书管借书，再复习本周，完成进度约有七成。";
        DictationEditor.Draft proseReview = DictationEditor.draft(prose, null, "", true).withMandarinReview(
            "我们先去图书馆借书，再复习本周，完成进度约有百分之七十。");
        same("separate prose correction and percentage",
            "我们先去图书馆借书，再复习本周，完成进度约有七成。", acceptAll(proseReview));
        String risksFormula = "我们先计算例题三的平房再出门看看天气。";
        DictationEditor.Draft conservative = DictationEditor.draft(risksFormula, null, "", true);
        same("a prose suggestion cannot introduce formula wording", conservative,
            conservative.withMandarinReview("我们先计算例题三的平方再出门看看天气。"));
        String quoted = "她说「今天我们去图书管看书」。";
        DictationEditor.Draft quote = DictationEditor.draft(quoted, null, "", true);
        same("quotes stay verbatim", quote, quote.withMandarinReview("她说「今天我们去图书馆看书」。"));
    }

    private static String confirmed(String raw, String prefix) {
        return acceptAll(DictationEditor.draft(raw, VoicePhraseHints.suggest(raw, prefix), "", true));
    }

    private static String acceptAll(DictationEditor.Draft draft) {
        BitSet selected = new BitSet();
        selected.set(0, draft.suggestions().size());
        return draft.withAcceptedTerms(selected);
    }

    private static String accept(DictationEditor.Draft draft, int index) {
        BitSet selected = new BitSet();
        selected.set(index);
        return draft.withAcceptedTerms(selected);
    }

    private static void same(String label, Object expected, Object found) {
        if (!java.util.Objects.equals(expected, found)) {
            throw new AssertionError(label + "\nExpected: " + expected + "\nActual:   " + found);
        }
        checks++;
    }

    private static void invalid(String rules) {
        try {
            DictationEditor.parseTerms(rules);
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError("Accepted invalid terms: " + rules);
    }
}
