// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.res.AssetManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/** Records an utterance into memory and ends it after a pause or an explicit stop. */
final class VoiceCapture {
    static final int DEFAULT_PAUSE_MILLIS = 1700;
    private static final int RATE = VoiceEngine.RATE;
    private static final int BLOCK = RATE / 50;
    volatile boolean stop;
    volatile boolean cancel;
    volatile long stoppedAt;
    long endedAt;

    interface Level { void sample(float amount); }

    float[] record(AssetManager assets, Runnable started, Level level, int maxSeconds, int pauseMillis)
            throws IOException {
        int minimum = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minimum <= 0) throw new IOException("麦克风无法以 16 kHz 录音");
        var audio = new SpeechCaptureBuffer(RATE, maxSeconds, pauseMillis);
        short[] frame = new short[BLOCK];
        AudioRecord microphone = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minimum * 2, BLOCK * 8));
        int untilUpdate = 0;
        try {
            if (microphone.getState() != AudioRecord.STATE_INITIALIZED) throw new IOException("麦克风未就绪");
            if (cancel || stop) return new float[0];
            microphone.startRecording();
            if (microphone.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IOException("麦克风不可用，请检查系统权限");
            }
            while (!stop && !cancel && audio.remaining() > 0) {
                int length = microphone.read(frame, 0, Math.min(BLOCK, audio.remaining()), AudioRecord.READ_BLOCKING);
                if (length < 0) throw new IOException("录音中断，请重试");
                if (length == 0) continue;
                if (audio.isEmpty() && !cancel && !stop) started.run();
                double rms = audio.append(frame, length);
                untilUpdate -= length;
                if (untilUpdate <= 0) {
                    level.sample((float) Math.min(1.0, rms * 12.0));
                    untilUpdate = RATE / 8;
                }
                if (audio.reachedPause()) break;
            }
        } finally {
            endedAt = stoppedAt > 0 ? stoppedAt : SystemClock.elapsedRealtime();
            if (microphone.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) microphone.stop();
            microphone.release();
        }
        return prepareForDecoding(audio, stop, assets, () -> cancel);
    }

    static float[] prepareForDecoding(SpeechCaptureBuffer audio, boolean userStopped, AssetManager assets,
                                      BooleanSupplier cancelled) {
        return audio.finish(cancelled.getAsBoolean(), userStopped,
            (pcm, length, peakRms) -> QuietSpeechDetector.hasSpeech(assets, pcm, length, peakRms, cancelled));
    }

    void requestStop() {
        stoppedAt = SystemClock.elapsedRealtime();
        stop = true;
    }
}
