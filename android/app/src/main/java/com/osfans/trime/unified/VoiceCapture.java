// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import android.content.res.AssetManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/** Reads the microphone into a single destination across manual pauses. */
final class VoiceCapture {
    static final int DEFAULT_PAUSE_MILLIS = 1700;
    private static final int RATE = VoiceEngine.RATE;
    private static final int BLOCK = RATE / 50;

    enum Source {
        RECOGNITION(MediaRecorder.AudioSource.VOICE_RECOGNITION),
        COMPATIBLE(MediaRecorder.AudioSource.MIC);

        final int androidSource;

        Source(int androidSource) { this.androidSource = androidSource; }

        Source alternate() { return this == RECOGNITION ? COMPATIBLE : RECOGNITION; }
    }

    enum Rejection {
        SILENCED, TOO_SHORT, NO_FRAMES, NO_SIGNAL, NO_SPEECH;

        boolean canTryOtherSource() { return this == NO_FRAMES || this == NO_SIGNAL || this == NO_SPEECH; }
    }

    final Source source;
    boolean splitDraft;
    String originalSpelling;
    BooleanSupplier bilingualBlocked;
    BooleanSupplier pauseBlocked;
    Rejection rejection;
    ShortVoiceCheck shortCheck;
    private final Object controls = new Object();
    private volatile boolean stop;
    private volatile boolean pause;
    volatile boolean cancel;
    private volatile long stoppedAt;
    private volatile long recordedFrames;
    long endedAt;

    VoiceCapture(Source source) { this.source = source; }

    interface Level { void sample(float amount); }

    interface PcmSink {
        int remaining();
        long frameCount();
        double append(short[] samples, int length) throws IOException;
        boolean reachedPause();
    }

    long elapsedSeconds() { return recordedFrames / RATE; }

    float[] record(AssetManager assets, Runnable started, Runnable paused, Level level, int maxSeconds, int pauseMillis)
            throws IOException {
        var audio = new SpeechCaptureBuffer(RATE, maxSeconds, pauseMillis);
        boolean silenced = recordInto(audio, started, paused, level);
        return bufferedSamples(audio, assets, silenced);
    }

    boolean recordToFile(VoicePcmRecording audio, Runnable started, Runnable paused, Level level) throws IOException {
        boolean silenced = recordInto(audio, started, paused, level);
        audio.seal();
        if (!audio.hasChangingSamples()) {
            reject(audio.frameCount(), audio.hasChangingSamples(), silenced);
        }
        return silenced;
    }

    float[] bufferedSamples(SpeechCaptureBuffer audio, AssetManager assets, boolean silenced) {
        float[] samples = silenced ? new float[0] : prepareChecked(audio, stop, assets, () -> cancel, shortCheck);
        if (samples.length == 0) reject(audio.frameCount(), audio.hasChangingSamples(), silenced);
        return samples;
    }

    private void reject(long frames, boolean changingSamples, boolean silenced) {
        if (cancel) return;
        rejection = frames == 0 && stop ? Rejection.TOO_SHORT : classifyRejection(frames, changingSamples, silenced);
        Log.i(VoiceRuntime.TAG, "Capture rejected: " + rejection + ", source=" + source
            + ", durationMs=" + (1000L * frames / RATE));
    }

    private boolean recordInto(PcmSink audio, Runnable started, Runnable paused, Level level) throws IOException {
        short[] frame = new short[BLOCK];
        boolean silenced = false;
        try {
            while (!stop && !cancel && audio.remaining() > 0) {
                silenced |= captureSegment(audio, frame, started, level);
                if (!pause || stop || cancel || audio.remaining() == 0 || audio.reachedPause()) break;
                paused.run();
                awaitResume();
            }
        } finally {
            endedAt = stoppedAt > 0 ? stoppedAt : SystemClock.elapsedRealtime();
        }
        return silenced;
    }

    private boolean captureSegment(PcmSink audio, short[] frame, Runnable started, Level level)
            throws IOException {
        int minimum = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minimum <= 0) throw new IOException("麦克风无法以 16 kHz 录音");
        AudioRecord microphone = new AudioRecord(source.androidSource, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(minimum * 2, BLOCK * 8));
        int untilUpdate = 0;
        boolean firstFrame = true;
        boolean silenced = false;
        try {
            if (microphone.getState() != AudioRecord.STATE_INITIALIZED) throw new IOException("麦克风未就绪");
            if (cancel || stop) return false;
            microphone.startRecording();
            if (microphone.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IOException("麦克风不可用，请检查系统权限");
            }
            while (!stop && !cancel && !pause && audio.remaining() > 0) {
                int length = microphone.read(frame, 0, Math.min(BLOCK, audio.remaining()), AudioRecord.READ_BLOCKING);
                if (cancel || pause) break;
                if (length < 0) throw new IOException("录音中断，请重试");
                if (length == 0) continue;
                double rms = audio.append(frame, length);
                recordedFrames = audio.frameCount();
                if (firstFrame && !stop) {
                    firstFrame = false;
                    started.run();
                }
                untilUpdate -= length;
                if (untilUpdate <= 0) {
                    level.sample((float) Math.min(1.0, rms * 12.0));
                    untilUpdate = RATE / 8;
                }
                if (audio.reachedPause()) break;
            }
        } finally {
            try {
                if (microphone.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                    if (!cancel) silenced = clientSilenced(microphone);
                    microphone.stop();
                }
            } finally {
                microphone.release();
            }
        }
        return silenced;
    }

    private void awaitResume() throws IOException {
        synchronized (controls) {
            try {
                while (pause && !stop && !cancel) controls.wait();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IOException("Recording interrupted", interrupted);
            }
        }
    }

    static Rejection classifyRejection(SpeechCaptureBuffer audio, boolean silenced) {
        return classifyRejection(audio.frameCount(), audio.hasChangingSamples(), silenced);
    }

    private static Rejection classifyRejection(long frames, boolean changingSamples, boolean silenced) {
        if (silenced) return Rejection.SILENCED;
        if (frames == 0) return Rejection.NO_FRAMES;
        if (frames < RATE / 4) return Rejection.TOO_SHORT;
        return changingSamples ? Rejection.NO_SPEECH : Rejection.NO_SIGNAL;
    }

    private static boolean clientSilenced(AudioRecord microphone) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        try {
            var configuration = microphone.getActiveRecordingConfiguration();
            return configuration != null && configuration.isClientSilenced();
        } catch (RuntimeException unavailable) {
            // Some audio implementations cannot report the active recording configuration.
            return false;
        }
    }

    static float[] prepareForDecoding(SpeechCaptureBuffer audio, boolean userStopped, AssetManager assets,
                                      BooleanSupplier cancelled) {
        return prepareChecked(audio, userStopped, assets, cancelled, null);
    }

    static float[] prepareChecked(SpeechCaptureBuffer audio, boolean userStopped, AssetManager assets,
                                    BooleanSupplier cancelled, ShortVoiceCheck check) {
        float[] samples = audio.finish(cancelled.getAsBoolean(), userStopped,
            (pcm, length, peakRms) -> QuietSpeechDetector.hasSpeech(assets, pcm, length, peakRms, cancelled)
                || (check != null && check.tryQuiet(assets, pcm, length, peakRms, cancelled)));
        if (check != null) check.finish(assets, samples, cancelled);
        return cancelled.getAsBoolean() ? new float[0] : samples;
    }

    void requestPause() { pause = true; }

    void resume() {
        synchronized (controls) {
            pause = false;
            controls.notifyAll();
        }
    }

    void requestStop() {
        synchronized (controls) {
            stoppedAt = SystemClock.elapsedRealtime();
            stop = true;
            controls.notifyAll();
        }
    }

    void requestCancel() {
        synchronized (controls) {
            cancel = true;
            controls.notifyAll();
        }
    }
}
