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
        manualLimitPreservesCapturedFrames();
        System.out.println("Five capture-buffer scenarios passed");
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

    private static void manualLimitPreservesCapturedFrames() {
        var take = new SpeechCaptureBuffer(RATE, 1, 0);
        feed(take, 10, (short) 1024);
        feed(take, 40, (short) 110);
        check(take.remaining() == 0, "recording exceeded its configured cap");
        check(take.finish(false, false).length == RATE, "cap discarded the quiet finish");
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
