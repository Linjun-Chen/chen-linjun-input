// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import java.io.IOException;
import java.util.Arrays;
import android.os.SystemClock;

/** Records an utterance into memory and ends it after a pause or an explicit stop. */
final class VoiceCapture {
    static final int DEFAULT_PAUSE_MILLIS = 1700;
    private static final int RATE = VoiceEngine.RATE;
    private static final int BLOCK = RATE / 50;
    private static final int WAIT_FOR_SPEECH = 8 * RATE;
    private static final int MIN_SPEECH = RATE / 6;
    volatile boolean stop;
    volatile boolean cancel;
    volatile long stoppedAt;
    long endedAt;

    interface Level { void sample(float amount); }

    float[] record(Runnable started, Level level) throws IOException {
        return record(started, level, 24, DEFAULT_PAUSE_MILLIS);
    }

    float[] record(Runnable started, Level level, int maxSeconds, int pauseMillis) throws IOException {
        int endPause = RATE * pauseMillis / 1000;
        int minimum = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minimum <= 0) throw new IOException("麦克风无法以 16 kHz 录音");
        AudioRecord microphone = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minimum * 2, BLOCK * 8));
        short[] frame = new short[BLOCK];
        float[] audio = new float[maxSeconds * RATE];
        int seen = 0;
        int speechSamples = 0;
        int lastLoud = 0;
        int untilUpdate = 0;
        double quiet = 0.002;
        try {
            if (microphone.getState() != AudioRecord.STATE_INITIALIZED) throw new IOException("麦克风未就绪");
            if (cancel || stop) return new float[0];
            microphone.startRecording();
            if (microphone.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IOException("麦克风不可用，请检查系统权限");
            }
            while (!stop && !cancel && seen < audio.length) {
                int length = microphone.read(frame, 0, Math.min(BLOCK, audio.length - seen), AudioRecord.READ_BLOCKING);
                if (length < 0) throw new IOException("录音中断，请重试");
                if (length == 0) continue;
                if (seen == 0 && !cancel && !stop) started.run();
                double square = 0;
                for (int index = 0; index < length; index++) {
                    float sample = frame[index] / 32768.0f;
                    audio[seen + index] = sample;
                    square += sample * sample;
                }
                seen += length;
                double rms = Math.sqrt(square / length);
                if (rms > Math.max(0.007, quiet * 2.7)) {
                    speechSamples += length;
                    lastLoud = seen;
                } else {
                    quiet = 0.98 * quiet + 0.02 * rms;
                }
                untilUpdate -= length;
                if (untilUpdate <= 0) {
                    level.sample((float) Math.min(1.0, rms * 12.0));
                    untilUpdate = RATE / 8;
                }
                if (endPause > 0 && speechSamples >= MIN_SPEECH && seen - lastLoud >= endPause) break;
                if (endPause > 0 && speechSamples < MIN_SPEECH && seen >= WAIT_FOR_SPEECH) break;
            }
            if (cancel || speechSamples < MIN_SPEECH) return new float[0];
            return Arrays.copyOf(audio, Math.min(seen, lastLoud + RATE / 3));
        } finally {
            endedAt = stoppedAt > 0 ? stoppedAt : SystemClock.elapsedRealtime();
            if (microphone.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) microphone.stop();
            microphone.release();
        }
    }

    void requestStop() {
        stoppedAt = SystemClock.elapsedRealtime();
        stop = true;
    }

    static int segmentEnd(float[] samples, int from) {
        int limit = from + 30 * RATE;
        if (samples.length <= limit) return samples.length;
        int best = limit;
        double quietest = Double.POSITIVE_INFINITY;
        for (int boundary = limit - 3 * RATE; boundary <= limit; boundary += BLOCK) {
            double energy = 0;
            for (int index = boundary - BLOCK; index < boundary; index++) energy += samples[index] * samples[index];
            if (energy <= quietest) {
                quietest = energy;
                best = boundary;
            }
        }
        return best;
    }
}
