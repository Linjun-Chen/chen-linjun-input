// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/** Runs the deterministic text suite on a desktop JDK without installing the APK. */
public final class DictationEditorTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        for (String line : Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] fields = line.split("\t", -1);
            String raw = literal(fields[1]);
            String expected = literal(fields[2]);
            same(fields[0] + " / " + raw, expected, DictationEditor.draft(raw, null, "", true).formatted);
        }
        String spoken = "今天先测试上下文窗口再用gogle drive同步频。";
        DictationEditor.Draft terminology = DictationEditor.draft(spoken, VoicePhraseHints.suggest(spoken, ""), "", true);
        same("uncertain term remains a suggestion", spoken, terminology.formatted);
        same("both contextual errors", "今天先测试上下文窗口再用 Google Drive 同步词频。", terminology.suggested);
        same("multiple changes require review each time", null, terminology.rememberableRule);
        String repeated = "我们用 Google Drive 同步频。";
        VoicePhraseHints.Suggestion correction = VoicePhraseHints.suggest(repeated, "");
        String rule = "frequency.missing-word";
        DictationEditor.Draft first = DictationEditor.draft(repeated, correction, "", true, Set.of());
        same("single correction can be remembered", rule, first.rememberableRule);
        same("first visit needs confirmation", repeated, first.formatted);
        DictationEditor.Draft next = DictationEditor.draft(repeated, correction, "", true, Set.of(rule));
        same("same unambiguous context", "我们用 Google Drive 同步词频。", next.formatted);
        same("remembered suggestion has no second review", null, next.suggested);
        same("remembered suggestion preserves original", repeated, next.raw);
        String noContext = "我们现在同步频。";
        same("remembered rule still requires its context", noContext, DictationEditor
            .draft(noContext, VoicePhraseHints.suggest(noContext, ""), "", true, Set.of(rule)).formatted);
        String quoted = "原话是「我们用 Google Drive 同步频」。";
        same("keep quotations even with remembered rules", quoted, DictationEditor
            .draft(quoted, VoicePhraseHints.suggest(quoted, "词库"), "", true, Set.of(rule)).formatted);
        same("different suggestion still requires review", repeated,
            DictationEditor.draft(repeated, correction, "", true, Set.of("weasel.name")).formatted);
        String earlier = "这里讨论键盘。接下来要同步词频快照。";
        same("editor context", "我已经处理词频。", VoicePhraseHints.suggest("我已经处理磁屏。", earlier).text);
        same("no editor context", null, VoicePhraseHints.suggest("我已经处理磁屏。", ""));
        same("a driver is not Drive", null, VoicePhraseHints.suggest("我刚更新了gogle driver。", "云盘备份。"));
        String snapshot = "手机每天同步磁屏快照。";
        VoicePhraseHints.Suggestion snapshotHint = VoicePhraseHints.suggest(snapshot, "");
        DictationEditor.Draft snapshotDraft = DictationEditor.draft(snapshot, snapshotHint, "", true);
        same("snapshot can use the term directly", "手机每天同步词频快照。", snapshotDraft.formatted);
        same("no extra review for an unambiguous term", null, snapshotDraft.suggested);
        same("keep what the recognizer heard", snapshot, snapshotDraft.raw);
        same("automatic correction follows the polish preference", snapshot,
            DictationEditor.draft(snapshot, snapshotHint, "", false).formatted);
        same("optional suggestion when automatic polishing is off", "手机每天同步词频快照。",
            DictationEditor.draft(snapshot, snapshotHint, "", false).suggested);
        String driveSync = "键盘用Google Drive同步频。";
        same("cloud sync in a keyboard context", "键盘用 Google Drive 同步词频。",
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
            DictationEditor.draft(snapshot, VoicePhraseHints.suggest(snapshot, "目前在测量磁场。"), "", true).formatted);
        String mixedConfidence = snapshot + "安装说明放到gitthub。";
        DictationEditor.Draft mixed = DictationEditor.draft(mixedConfidence,
            VoicePhraseHints.suggest(mixedConfidence, ""), "", true);
        same("keep confident change alongside optional term", "手机每天同步词频快照。安装说明放到gitthub。", mixed.formatted);
        same("other spellings await review", "手机每天同步词频快照。安装说明放到 GitHub。", mixed.suggested);
        same("only the remaining term can be remembered", "repo.recognition", mixed.rememberableRule);
        same("unknown terms preserved", "请和袁梓淇确认。", DictationEditor.draft("请和袁梓淇确认。", null, "", true).formatted);
        same("personal term", "请让魏子琪和顾工来一下。",
            DictationEditor.draft("请让卫子琪和顾工来一下。", null, "卫子琪=魏子琪\n卫子=另一位", true).formatted);
        same("no cascade", "魏子琪和安悦。",
            DictationEditor.draft("卫子琪和安悦。", null, "卫子琪=魏子琪\n魏子琪=郑梓琪", true).formatted);
        same("personal alias literal punctuation", "请带 $PD 过来。",
            DictationEditor.draft("请带 alpha 过来。", null, "alpha=$PD", true).formatted);
        same("personal alias does not match a domain", "到alpha.dev查看。",
            DictationEditor.draft("到alpha.dev查看。", null, "alpha=Alpha", true).formatted);
        same("original after local edits", "嗯，找一下卫子琪。",
            DictationEditor.draft("嗯，找一下卫子琪。", null, "卫子琪=魏子琪", true).raw);
        same("polish disabled", "呃，预算是3000元，不对，是3500元。",
            DictationEditor.draft("呃，预算是3000元，不对，是3500元。", null, "", false).formatted);
        invalid("无等号");
        invalid("旧写法=");
        invalid("同样的=同样的");
        invalid("旧写法=新写法\n旧写法=别的写法");
        invalid("a=乙");
        System.out.println("Passed " + checks + " dictation checks");
    }

    private static String literal(String text) {
        return text.replace("\\n", "\n").replace("\\x60", Character.toString(96));
    }

    private static void same(String label, String expected, Object found) {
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
