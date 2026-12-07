// SPDX-License-Identifier: MIT
package local.rime.voice;

import java.util.Arrays;

public final class SpeechCaptureBufferTest {
    private static final int RATE = 16000;
    private static final int FRAME = RATE / 50;

    public static void main(String[] args) {
        releasePreservesQuietTail();
        tapStopPreservesQuietTail();
        automaticPauseUsesItsOriginalBoundary();
        cancelAndSilenceDoNotTranscribe();
        flatInputWithAnOffsetDoesNotTranscribe();
        manualLimitPreservesCapturedFrames();
        recoveryKeepsTheOriginalPcm();
        recoverySkipsEmptyCancelledAndAcceptedTakes();
        automaticTimeoutRecoversQuietSpeech();
        numberReviewKeepsPaddingAndOriginalAudio();
        numberReviewLeavesShortTailsAndSilenceAlone();
        System.out.println("Eleven capture-buffer scenarios passed");
    }

    private static void releasePreservesQuietTail() {
        var take = new SpeechCaptureBuffer(RATE, 24, 0);
        feed(take, 20, (short) 1024);
        feed(take, 45, (short) 110);
        check(!take.reachedPause(), "manual recording must keep listening");
        assertQuietTail(take.finish(false, true));
    }

    private static void tapStopPreservesQuietTail() {
        var take = new SpeechCaptureBuffer(RATE, 24, 1700);
        feed(take, 20, (short) 1024);
        feed(take, 45, (short) 110);
        check(!take.reachedPause(), "tap stop precedes the automatic timeout");
        assertQuietTail(take.finish(false, true));
    }

    private static void assertQuietTail(float[] audio) {
        check(audio.length == 65 * FRAME, "keep all captured frames on a user stop");
        check(audio[20 * FRAME - 1] == 1024 / 32768f, "speech PCM changed");
        check(audio[audio.length - 1] == 110 / 32768f, "quiet PCM changed");
    }

    private static void automaticPauseUsesItsOriginalBoundary() {
        var take = new SpeechCaptureBuffer(RATE, 24, 1700);
        feed(take, 20, (short) 1024);
        feed(take, 84, (short) 0);
        check(!take.reachedPause(), "automatic stop was too early");
        feed(take, 1, (short) 0);
        check(take.reachedPause(), "automatic stop missed the configured pause");
        check(take.finish(false, false).length == 20 * FRAME + RATE / 3, "automatic tail changed");
    }

    private static void cancelAndSilenceDoNotTranscribe() {
        var cancelled = new SpeechCaptureBuffer(RATE, 24, 0);
        feed(cancelled, 20, (short) 1024);
        check(cancelled.finish(true, true).length == 0, "cancelled speech was retained");
        var silent = new SpeechCaptureBuffer(RATE, 24, 1700);
        feed(silent, 399, (short) 0);
        check(!silent.reachedPause(), "initial timeout was too early");
        feed(silent, 1, (short) 0);
        check(silent.reachedPause(), "initial timeout did not stop");
        check(silent.finish(false, false).length == 0, "silence should never transcribe");
        var impulse = new SpeechCaptureBuffer(RATE, 24, 0);
        feed(impulse, 8, (short) 3000);
        check(impulse.finish(false, true).length == 0, "a short impulse is below the speech threshold");
    }

    private static void flatInputWithAnOffsetDoesNotTranscribe() {
        var automatic = new SpeechCaptureBuffer(RATE, 24, 1700);
        short[] frame = new short[FRAME];
        Arrays.fill(frame, (short) 9000);
        frame[0] = 8999;
        frame[1] = 9001;
        for (int index = 0; index < 399; index++) automatic.append(frame, frame.length);
        check(!automatic.reachedPause(), "flat input stopped before the initial timeout");
        automatic.append(frame, frame.length);
        check(automatic.reachedPause(), "loud flat input missed the initial timeout");

        SpeechCaptureBuffer.SpeechCheck unexpected = (pcm, length, peak) -> {
            throw new AssertionError("flat input reached the speech detector");
        };
        check(automatic.finish(false, false, unexpected).length == 0, "flat input reached the decoder");
        var manual = new SpeechCaptureBuffer(RATE, 24, 0);
        feed(manual, 20, Short.MIN_VALUE);
        check(!manual.reachedPause(), "manual input has no automatic timeout");
        check(manual.finish(false, true, unexpected).length == 0, "clipped fixed level reached the decoder");
    }

    private static void manualLimitPreservesCapturedFrames() {
        var take = new SpeechCaptureBuffer(RATE, 1, 0);
        feed(take, 10, (short) 1024);
        feed(take, 40, (short) 110);
        check(take.remaining() == 0, "recording exceeded its configured cap");
        check(take.finish(false, false).length == RATE, "cap discarded the quiet finish");
    }

    private static void recoveryKeepsTheOriginalPcm() {
        var take = new SpeechCaptureBuffer(RATE, 24, 1700);
        feed(take, 20, (short) 83);
        feed(take, 6, (short) 20);
        float[] result = take.finish(false, true, (audio, length, peak) -> {
            check(length == 26 * FRAME, "recovery received incomplete audio");
            check(Math.abs(peak - 83 / 32768.0) < 1e-7, "recorded peak level differs");
            return true;
        });
        check(result.length == 26 * FRAME, "recovery discarded the take");
        check(result[0] == 83 / 32768f && result[result.length - 1] == 20 / 32768f,
            "recovery changed the recorded PCM");
        check(take.finish(false, true, (audio, length, peak) -> false).length == 0,
            "non-speech was passed to recognition");
    }

    private static void recoverySkipsEmptyCancelledAndAcceptedTakes() {
        SpeechCaptureBuffer.SpeechCheck unexpected = (audio, length, peak) -> {
            throw new AssertionError("this recording should bypass recovery");
        };
        var manual = new SpeechCaptureBuffer(RATE, 24, 0);
        check(manual.finish(false, true, unexpected).length == 0, "empty take reached recognition");
        feed(manual, 20, (short) 83);
        check(manual.finish(true, true, unexpected).length == 0, "cancelled quiet take was retained");
        feed(manual, 20, (short) 1024);
        check(manual.finish(false, true, unexpected).length == 40 * FRAME,
            "already accepted speech was changed");
    }

    private static void automaticTimeoutRecoversQuietSpeech() {
        var automatic = new SpeechCaptureBuffer(RATE, 24, 1700);
        feed(automatic, 50, (short) 83);
        feed(automatic, 350, (short) 0);
        check(automatic.reachedPause(), "automatic timeout was changed");
        float[] recovered = automatic.finish(false, false, (audio, length, peak) -> {
            check(length == 8 * RATE && audio[50 * FRAME - 1] == 83 / 32768f,
                "automatic recovery received different PCM");
            return true;
        });
        check(recovered.length == 8 * RATE && recovered[recovered.length - 1] == 0,
            "automatic recovery discarded or trimmed the take");
        check(automatic.finish(false, false, (audio, length, peak) -> false).length == 0,
            "non-speech at the automatic timeout reached recognition");
    }

    private static void numberReviewKeepsPaddingAndOriginalAudio() {
        float[] original = new float[2 * RATE];
        Arrays.fill(original, RATE / 5, RATE, 0.01f);
        float[] shorter = SpeechCaptureBuffer.shortenQuietTail(original, RATE);
        check(shorter.length == 132 * RATE / 100, "preserve 320 milliseconds after the last speech frame");
        check(original.length == 2 * RATE && Arrays.equals(shorter, Arrays.copyOf(original, shorter.length)),
            "review changed part of the original PCM");
    }

    private static void numberReviewLeavesShortTailsAndSilenceAlone() {
        float[] samples = new float[2 * RATE];
        check(SpeechCaptureBuffer.shortenQuietTail(samples, RATE) == samples, "silence needs no retry");
        Arrays.fill(samples, RATE, 3 * RATE / 2, 0.01f);
        check(SpeechCaptureBuffer.shortenQuietTail(samples, RATE) == samples, "don't recrop a short tail");
        Arrays.fill(samples, 9 * RATE / 5, 19 * RATE / 10, 0.003f);
        check(SpeechCaptureBuffer.shortenQuietTail(samples, RATE) == samples, "preserve quiet speech at the end");
    }

    private static void feed(SpeechCaptureBuffer take, int count, short sample) {
        short[] frame = new short[FRAME];
        Arrays.fill(frame, sample);
        for (int index = 0; index < count; index++) take.append(frame, frame.length);
    }

    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }
}
