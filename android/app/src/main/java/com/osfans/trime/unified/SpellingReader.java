// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.io.File;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/**
 * Owned by VoiceRuntime's serial review worker. Only model weights may be
 * prepared speculatively. No stream, recording, editor or transcript is kept.
 */
final class SpellingReader implements AutoCloseable {
    interface Backend {
        void load(File model) throws IOException;
        String read(float[] samples);
        void release();
    }

    private final Backend backend;
    private File loaded;
    private boolean opened;

    SpellingReader(Backend backend) {
        this.backend = backend;
    }

    SpellingReader() {
        this(new Backend() {
            private final VoiceEngine reader = new VoiceEngine();
            @Override public void load(File model) throws IOException {
                reader.prepareSpelling(model);
            }
            @Override public String read(float[] audio) {
                // VoiceEngine creates a new OfflineStream and releases it on every call.
                return reader.decode(audio);
            }
            @Override public void release() { reader.close(); }
        });
    }

    boolean prepare(File directory, BooleanSupplier active) {
        try {
            if (directory != null && active.getAsBoolean()) {
                if (!directory.equals(loaded)) {
                    close();
                    opened = true;
                    backend.load(directory);
                    loaded = directory;
                }
                if (active.getAsBoolean()) return true;
            }
        } catch (IOException | RuntimeException | LinkageError | OutOfMemoryError unavailable) {
            // Preparation is optional. Leave the first transcript untouched.
        }
        close();
        return false;
    }

    String review(File directory, float[] samples, BooleanSupplier active) {
        try {
            if (samples != null && VoiceEngine.supportsLetterReview(samples.length) && prepare(directory, active)) {
                String heard = backend.read(samples);
                if (heard != null && active.getAsBoolean()) return heard;
            }
        } catch (RuntimeException | LinkageError | OutOfMemoryError unavailable) {
            // A late or unavailable review never blocks use of the original.
        } finally {
            close();
        }
        return "";
    }

    @Override public void close() {
        if (!opened) return;
        opened = false;
        loaded = null;
        backend.release();
    }
}
