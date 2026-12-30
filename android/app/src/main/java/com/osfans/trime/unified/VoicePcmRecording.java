// SPDX-License-Identifier: MIT
package com.osfans.trime.unified;

import java.io.Closeable;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.function.BooleanSupplier;

/** Temporary PCM with a bounded read/write buffer regardless of recording length. */
final class VoicePcmRecording implements Closeable, VoiceCapture.PcmSink {
    private final int rate;
    private final int pauseMillis;
    private final FileChannel file;
    private final SpeechCaptureBuffer.Signal signal;
    private final byte[] bytes = new byte[32 * 1024];
    private int buffered;
    private long frames;

    VoicePcmRecording(File cache, int rate, int pauseMillis) throws IOException {
        this.rate = rate;
        this.pauseMillis = pauseMillis;
        signal = new SpeechCaptureBuffer.Signal(rate, pauseMillis);
        Path entry = Files.createTempFile(cache.toPath(), "dictation-", ".pcm");
        try {
            file = FileChannel.open(entry, StandardOpenOption.READ, StandardOpenOption.WRITE,
                StandardOpenOption.DELETE_ON_CLOSE);
        } catch (IOException | RuntimeException failed) {
            try {
                Files.deleteIfExists(entry);
            } catch (IOException cleanup) {
                failed.addSuppressed(cleanup);
            }
            throw failed;
        }
    }

    @Override public int remaining() { return Integer.MAX_VALUE; }
    @Override public long frameCount() { return frames; }
    @Override public boolean reachedPause() { return signal.reachedPause(); }
    boolean hasChangingSamples() { return signal.hasChangingSamples(); }

    @Override public double append(short[] samples, int length) throws IOException {
        for (int i = 0; i < length; i++) {
            if (buffered == bytes.length) seal();
            int sample = samples[i];
            bytes[buffered++] = (byte) sample;
            bytes[buffered++] = (byte) (sample >> 8);
        }
        frames += length;
        return signal.observe(samples, length);
    }

    void seal() throws IOException {
        if (buffered == 0) return;
        ByteBuffer pending = ByteBuffer.wrap(bytes, 0, buffered);
        while (pending.hasRemaining()) file.write(pending);
        buffered = 0;
    }

    SpeechCaptureBuffer readBuffered(int maxSeconds, BooleanSupplier cancelled) throws IOException {
        if (frames > (long) rate * maxSeconds) throw new IOException("Recording exceeds buffer size");
        var output = new SpeechCaptureBuffer(rate, (int) ((frames + rate - 1) / rate), pauseMillis);
        var block = new short[rate / 50];
        file.position(0);
        for (long from = 0; from < frames && !cancelled.getAsBoolean();) {
            int count = (int) Math.min(block.length, frames - from);
            readSamples(count);
            for (int i = 0; i < count; i++) block[i] = sample(i);
            output.append(block, count);
            from += count;
        }
        return output;
    }

    float[] window(long from, int maximum) throws IOException {
        int length = (int) Math.min(maximum, frames - from);
        var output = new float[length];
        file.position(from * 2);
        for (int offset = 0; offset < length;) {
            int count = Math.min(length - offset, bytes.length / 2);
            readSamples(count);
            for (int i = 0; i < count; i++) output[offset + i] = sample(i) / 32768.0f;
            offset += count;
        }
        return output;
    }

    private short sample(int index) {
        return (short) ((bytes[index * 2] & 0xff) | (bytes[index * 2 + 1] << 8));
    }

    private void readSamples(int count) throws IOException {
        ByteBuffer destination = ByteBuffer.wrap(bytes, 0, count * 2);
        while (destination.hasRemaining()) {
            if (file.read(destination) < 0) throw new EOFException("Incomplete dictation audio");
        }
    }

    @Override public void close() throws IOException { file.close(); }
}
