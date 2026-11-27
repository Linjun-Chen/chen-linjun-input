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
        String spoken = "今天先测试上下文窗口再用gle drive同步频。";
        DictationEditor.Draft terminology = DictationEditor.draft(spoken, VoicePhraseHints.suggest(spoken, ""), "", true);
        same("uncertain term remains a suggestion", spoken, terminology.formatted);
        same("both contextual errors", "今天先测试上下文窗口再用 Google Drive 同步词频。", terminology.suggested);
        same("multiple changes require review each time", null, terminology.rememberableRule);
        String repeated = "我们今天同步频。";
        VoicePhraseHints.Suggestion correction = VoicePhraseHints.suggest(repeated, "输入法词库已经备份。");
        String rule = "frequency.missing-word";
        DictationEditor.Draft first = DictationEditor.draft(repeated, correction, "", true, Set.of());
        same("single correction can be remembered", rule, first.rememberableRule);
        same("first visit needs confirmation", repeated, first.formatted);
        DictationEditor.Draft next = DictationEditor.draft(repeated, correction, "", true, Set.of(rule));
        same("same unambiguous context", "我们今天同步词频。", next.formatted);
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
        String mixedConfidence = snapshot + "安装说明放到GHub。";
        DictationEditor.Draft mixed = DictationEditor.draft(mixedConfidence,
            VoicePhraseHints.suggest(mixedConfidence, ""), "", true);
        same("keep confident change alongside optional term", "手机每天同步词频快照。安装说明放到GHub。", mixed.formatted);
        same("other spellings await review", "手机每天同步词频快照。安装说明放到 GitHub。", mixed.suggested);
        same("only the remaining term can be remembered", "repo.recognition", mixed.rememberableRule);
        same("cloud file action with two clear recognition errors",
            "今天先检查上下文窗口，再用 Google Drive 同步词频。",
            polished("今天先检查上下文窗口，再用gogle drive同步频。", ""));
        same("Rime before input method", "我们现在配置 Rime 输入法。",
            polished("我们现在配置rme输入法。", ""));
        same("keyboard term after update context", "本次更新只同步词频，不用复制安装文件。",
            polished("本次更新只同步磁频，不用复制安装文件。", "请先备份词库。"));
        same("tool name linked to a snapshot", "等小狼豪豪写完快照。等小狼毫写完快照再退出。",
            polished("等小狼豪豪写完快照。等小狼嚎写完快照再退出。", ""));
        same("GitHub with a repository action", "请把文档更新到 GitHub。",
            polished("请把文档更新到gitthub。", ""));
        same("SenseVoice named in a model discussion", "试一下 SenseVoice 的离线识别。",
            polished("试一下sensense voice的离线识别。", ""));
        same("a peripheral utility keeps its name", null,
            VoicePhraseHints.suggest("按安装说明配置罗技鼠标的GHub。", "在 GitHub 下载过源码。"));
        same("rhyming in a different context keeps its meaning", null,
            VoicePhraseHints.suggest("这个英文单词的rhyme叫什么？", "Rime 输入法已经配置好了。"));
        String rhymeDeployment = "更新Rhyme的词库后重新部署。";
        VoicePhraseHints.Suggestion rhymeHint = VoicePhraseHints.suggest(rhymeDeployment, "在这个 Rime 方案里操作。");
        DictationEditor.Draft rhyme = DictationEditor.draft(rhymeDeployment, rhymeHint, "", true, Set.of("rime.recognition"));
        same("a previously remembered spelling does not authorize a homophone", rhymeDeployment, rhyme.formatted);
        same("an ambiguous product name is offered separately", "更新 Rime 的词库后重新部署。", rhyme.suggested);
        same("a drive acronym without the file context is optional", "去看下gogle drive的文件。",
            polished("去看下gogle drive的文件。", ""));
        same("the complete term from an audio workflow stays put", "请用 Google Drive 同步频谱。",
            polished("请用google drive同步频谱。", "词频同步已经配置好了。"));
        same("a quoted term remains as spoken", "原话是「用gogle drive同步频」。",
            polished("原话是「用gogle drive同步频」。", ""));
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
            DictationEditor.draft(codeSwitch, null, "", true, false, true, Set.of()).formatted);
        same("mixed speech spacing disabled", codeSwitch,
            DictationEditor.draft(codeSwitch, null, "", true, false, false, Set.of()).formatted);
        same("original mixed speech remains available", codeSwitch,
            DictationEditor.draft(codeSwitch, null, "", true, false, true, Set.of()).raw);
        String technical = "用C++访问https://example.com/a?x=1，账号dev@example.com，接口USB-C和路径C:\\src\\App。";
        same("mixed spacing preserves technical tokens", technical,
            DictationEditor.draft(technical, null, "", true, false, true, Set.of()).formatted);
        invalid("无等号");
        invalid("旧写法=");
        invalid("同样的=同样的");
        invalid("旧写法=新写法\n旧写法=别的写法");
        invalid("a=乙");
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

    private static String polished(String raw, String prefix) {
        return DictationEditor.draft(raw, VoicePhraseHints.suggest(raw, prefix), "", true).formatted;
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
