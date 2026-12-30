// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import ai.onnxruntime.OrtException;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Associates the raw transcript with the original windows while its draft is open. */
final class VoiceReviewAudio implements AutoCloseable {
    private final float[] buffered;
    private final VoicePcmRecording file;
    private final List<Segment> segments = new ArrayList<>();
    private final AtomicBoolean closed = new AtomicBoolean();

    VoiceReviewAudio(float[] samples, VoicePcmRecording file) {
        buffered = samples;
        this.file = file;
    }

    void add(String part, int textOffset, long frameOffset, int frames) {
        if (MandarinContext.canScore(part)) segments.add(new Segment(part, textOffset, frameOffset, frames));
    }

    boolean isEmpty() { return segments.isEmpty(); }

    boolean isOpen() { return !closed.get(); }

    VoicePhraseHints.Change suggest(VoiceEngine second, File speech, File context, BooleanSupplier active)
            throws IOException, OrtException {
        List<Candidate> candidates = new ArrayList<>();
        try {
            if (!active.getAsBoolean()) return null;
            var lexicon = new MandarinContext.Lexicon(context);
            second.prepare(speech, "auto");
            for (Segment segment : segments) {
                if (!active.getAsBoolean()) return null;
                String heard = second.decodeMandarinSpeech(samples(segment));
                for (VoicePhraseHints.Change change : MandarinContext.candidates(segment.text, heard, lexicon)) {
                    if (!lexicon.protects(segment.text, change)) candidates.add(new Candidate(segment, change));
                }
            }
        } finally {
            second.close();
        }
        if (candidates.isEmpty() || !active.getAsBoolean()) return null;
        VoicePhraseHints.Change accepted = null;
        try (var model = new MandarinContext.Model(context)) {
            for (Candidate candidate : candidates) {
                if (!active.getAsBoolean()) return null;
                if (!model.supports(candidate.segment.text, candidate.change)) continue;
                if (accepted != null) return null;
                var change = candidate.change;
                int offset = candidate.segment.textOffset;
                accepted = new VoicePhraseHints.Change(offset + change.start, offset + change.end,
                    change.before, change.spelling);
            }
        }
        return accepted;
    }

    private float[] samples(Segment segment) throws IOException {
        if (file != null) return file.window(segment.frameOffset, segment.frames);
        if (segment.frameOffset == 0 && segment.frames == buffered.length) return buffered;
        int start = Math.toIntExact(segment.frameOffset);
        return Arrays.copyOfRange(buffered, start, start + segment.frames);
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true) || file == null) return;
        try {
            file.close();
        } catch (IOException error) {
            Log.w(VoiceRuntime.TAG, "Could not close review audio");
        }
    }

    private static final class Segment {
        final String text;
        final int textOffset;
        final long frameOffset;
        final int frames;

        Segment(String text, int textOffset, long frameOffset, int frames) {
            this.text = text;
            this.textOffset = textOffset;
            this.frameOffset = frameOffset;
            this.frames = frames;
        }
    }

    private static final class Candidate {
        final Segment segment;
        final VoicePhraseHints.Change change;

        Candidate(Segment segment, VoicePhraseHints.Change change) {
            this.segment = segment;
            this.change = change;
        }
    }
}
