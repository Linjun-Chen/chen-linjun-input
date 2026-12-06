// SPDX-License-Identifier: MIT
package local.rime.voice;

import java.util.Arrays;

public final class SpeechSegmentsTest {
    private static final int RATE = 16_000;

    public static void main(String[] args) {
        for (boolean continuous : new boolean[] {false, true}) {
            require(SpeechSegments.needsSegmentation(40 * RATE, RATE, continuous, true) == continuous,
                "keep the selected recording mode through forty seconds");
            require(SpeechSegments.needsSegmentation(40 * RATE + 1, RATE, continuous, true),
                "bound X-ASR decoding in either recording mode");
            require(SpeechSegments.needsSegmentation(25 * RATE, RATE, continuous, false) == continuous,
                "retain the existing SenseVoice recording modes");
        }
        float[] shortUtterance = tone(3);
        require(SpeechSegments.end(shortUtterance, 0, RATE) == shortUtterance.length, "short speech stays intact");

        float[] speechWithPauses = tone(30);
        Arrays.fill(speechWithPauses, 10 * RATE, 10 * RATE + RATE / 2, .002f);
        Arrays.fill(speechWithPauses, 16 * RATE, 16 * RATE + RATE / 2, .006f);
        int cut = SpeechSegments.end(speechWithPauses, 0, RATE);
        require(cut > 16 * RATE && cut < 16 * RATE + RATE / 2, "prefer the sustained pause closest to the middle");
        require(SpeechSegments.end(speechWithPauses, cut, RATE) == speechWithPauses.length, "preserve the remaining speech");

        float[] speechWithHesitation = tone(21);
        Arrays.fill(speechWithHesitation, 15 * RATE, 15 * RATE + RATE / 10, .001f);
        require(SpeechSegments.end(speechWithHesitation, 0, RATE) == speechWithHesitation.length, "keep a brief hesitation within its phrase");

        float[] uninterrupted = tone(60);
        int segments = 0;
        for (int from = 0; from < uninterrupted.length; segments++) {
            int next = SpeechSegments.end(uninterrupted, from, RATE);
            require(next > from && next - from <= 24 * RATE, "bound long decoding windows and always advance");
            from = next;
        }
        require(segments == 3, "split uninterrupted speech into bounded windows");
        transcript("我的父母注重英文教育", "我的", "父母注重英文教育");
        transcript("x的平方等于四", "x", "的平方等于四");
        transcript("二的平方等于四。", "二的", "", "平方等于四。");
        transcript("音频解码结束。准备提交", "音频解码结束。", "准备提交");
        transcript("save the résumé as PDF", "save the", "résumé", "as PDF");
        transcript("Open Google Drive 同步词频", "", "Open Google", "Drive 同步词频");
        transcript("Version 12. Next step", "Version", "12.", "Next step");
        transcript("运行第 12 步", "运行第 ", "12 步");
        transcript("Completed? Yes\nNow resume", "Completed?", "Yes\n", "Now resume");
        transcript("保存到 Google Drive。", "保存到 Google Drive", "。");
        System.out.println("Long dictation window checks passed.");
    }

    private static void transcript(String expected, String... parts) {
        StringBuilder text = new StringBuilder();
        for (String part : parts) {
            SpeechSegments.appendPart(text, part);
        }
        require(expected.contentEquals(text), "expected " + expected + ", got " + text);
    }

    private static float[] tone(int seconds) {
        float[] samples = new float[seconds * RATE];
        Arrays.fill(samples, .055f);
        return samples;
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
