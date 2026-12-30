// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.content.res.AssetManager;
import ai.onnxruntime.*;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.function.BooleanSupplier;

/**
 * Only for a finished, short take. No transcript, speaker history or microphone state is used.
 * The classifier may request a preview, never erase a transcript, rewrite it or stop capture.
 * Hold one instance per take, using the existing recorder executor. Do not call from the UI.
 */
final class ShortVoiceCheck {
    static final String ASSET = "speech/voice-start.onnx";
    static final int MODEL_BYTES = 3_997_445;
    static final int FRAME = 15_600; // A single YAMNet patch at 16 kHz
    private static final int MAX = 48_000;
    private static final int MIN = 4_000;
    private static final float UNKNOWN = -1f;
    private static final float CONFIRM_BELOW = .60f;
    private static final float MIXED_EVENT = .02f;
    // Only an ambiguous whole-window score may trigger extra checks.
    private static final float RECOVER_AT = .88f;
    private static final int[] EVENTS = {13, 15, 19, 23, 33, 34, 36, 42, 43, 44, 45};
    private boolean checked;
    private float support = UNKNOWN;
    private boolean recovered;
    private boolean preview;
    private boolean possibleEvent;

    boolean needsPreview() { return preview; }
    boolean recoveredQuietSpeech() { return recovered; }
    boolean classified() { return checked && support >= 0; }

    static boolean review(int length, float confidence) {
        if (length < MIN) return true;
        if (length > MAX) return false;
        if (confidence < 0 || !Float.isFinite(confidence)) return length < 5_600;
        return confidence < CONFIRM_BELOW;
    }

    /** Never bypass the original empty input, short tap, DC-only, clipping or cancel safeguards. */
    static boolean recoverable(float[] pcm, int length, double peakRms) {
        if (length < MIN || length > 24_000 || length > pcm.length || !(peakRms >= .00025 && peakRms < .012)) return false;
        double min = Math.max(.00013, .10 * peakRms);
        double threshold = 320 * min * min;
        int active = 0;
        for (int i = 0; i + 320 <= length; i += 320) {
            double sum = 0, ss = 0;
            for (int j = i; j < i + 320; ++j) {
                float s = pcm[j];
                sum += s;
                ss += s * s;
            }
            if (ss - sum * sum / 320 > threshold && ++active >= 6) return true;
        }
        return false;
    }

    boolean tryQuiet(AssetManager assets, float[] pcm, int length, double peakRms, BooleanSupplier stop) {
        if (stop.getAsBoolean() || !recoverable(pcm, length, peakRms)) return false;
        check(assets, pcm, length, stop);
        recovered = !stop.getAsBoolean() && support >= RECOVER_AT;
        return recovered;
    }

    void finish(AssetManager assets, float[] samples, BooleanSupplier stop) {
        if (samples.length == 0 || samples.length > MAX || stop.getAsBoolean()) return;
        if (samples.length >= MIN && !checked) check(assets, samples, samples.length, stop);
        preview = review(samples.length, support) || possibleEvent;
    }

    private void check(AssetManager assets, float[] pcm, int length, BooleanSupplier stop) {
        checked = true;
        if (assets == null || stop.getAsBoolean()) return;
        float[] frame = new float[FRAME];
        try {
            int start = strongest(pcm, length);
            if (start < 0 || !normalize(pcm, start, Math.min(FRAME, length), frame)) { support = 0; return; }
            if (stop.getAsBoolean()) return;
            float[] scores = Model.run(assets, frame);
            support = speech(scores);
            // A throat clear can have both a high Speech score and a separate event score.
            // Keep recovery and transcription independent of the decision to ask for review.
            possibleEvent = support >= 0 && event(scores);
            boolean borderline = needsTail(length, scores);
            // A brief burst can sound like confident speech in a whole patch.
            // Preserve the existing checks. The additional vocal check can ask for
            // a preview only after corroboration in non-overlapping time spans.
            boolean vocal = needsVocalCheck(length, scores);
            if (!possibleEvent && !stop.getAsBoolean() && support >= CONFIRM_BELOW && length >= 2 * MIN) {
                boolean irregular = support >= .90f && irregular(frame);
                boolean compare = borderline || irregular || nonSpeech(scores) >= .0005f;
                // Reuse a single cleared scratch buffer for every classifier window.
                if (compare || vocal) {
                    int span = Math.min(FRAME, length);
                    int offset = span / 2;
                    if (normalize(pcm, start + offset, span - offset, frame) && !stop.getAsBoolean()) {
                        possibleEvent = extraCheck(assets, frame, scores, pcm, length, start, offset,
                                borderline, vocal, irregular, compare, stop);
                    }
                }
            }
        } catch (Exception | LinkageError | OutOfMemoryError unavailable) {
            // Continue via the original recognizer. A missing optional asset cannot lose a word.
            support = UNKNOWN;
        } finally {
            Arrays.fill(frame, 0f);
        }
    }

    /** Choose a single window by energy, remove DC and normalize only the classifier's copy. */
    static boolean window(float[] pcm, int n, float[] out) {
        if (out.length != FRAME || out == pcm) return false;
        int start = strongest(pcm, n);
        return start >= 0 && normalize(pcm, start, Math.min(n, FRAME), out);
    }

    private static int strongest(float[] pcm, int n) {
        if (n < MIN || n > MAX || n > pcm.length) return -1;
        int size = Math.min(n, FRAME);
        double power = 0, best = -1;
        int start = 0;
        for (int i = 0; i < n; ++i) {
            double a = pcm[i];
            if (!Double.isFinite(a)) return -1;
            power += a * a;
            if (i >= size) {
                double b = pcm[i - size];
                power -= b * b;
            }
            if (i + 1 >= size && power > best) { best = power; start = i + 1 - size; }
        }
        return start;
    }

    private static boolean normalize(float[] pcm, int start, int size, float[] out) {
        double sum = 0;
        for (int i = start; i < start + size; ++i) sum += pcm[i];
        float mean = (float) (sum / size), peak = 0;
        for (int i = start; i < start + size; ++i) peak = Math.max(peak, Math.abs(pcm[i] - mean));
        if (!(peak >= .0001f)) return false;
        float scale = Math.min(256f, .3f / peak);
        int pad = (FRAME - size) / 2;
        Arrays.fill(out, 0f);
        for (int i = 0; i < size; ++i) out[pad + i] = (pcm[start + i] - mean) * scale;
        return true;
    }

    static float speech(float[] scores) {
        if (scores == null || scores.length != 46) return UNKNOWN;
        for (float value : scores) if (!(value >= 0 && value <= 1)) return UNKNOWN;
        float highest = 0;
        // Speech, child speech, conversation, narration, synthesized speech and whispering.
        for (int i : new int[]{0, 1, 2, 3, 5, 12}) {
            highest = Math.max(scores[i], highest);
        }
        return highest;
    }

    /** Only affects whether we show the original text before insertion. */
    static boolean event(float[] scores) {
        if (scores == null || scores.length != 46) return false;
        // YAMNet indices: laughter, giggle, sob, sigh, groan, grunt, breathing,
        // cough, throat clearing, sneeze and sniff. Scores are not mutually exclusive.
        return nonSpeech(scores) >= MIXED_EVENT;
    }

    private static float nonSpeech(float[] scores) {
        float result = 0;
        for (int i : EVENTS) {
            if (scores[i] > result && scores[i] <= 1f) result = scores[i];
        }
        return result;
    }

    // This never bypasses a requested preview. Clear speech needs no extra work.
    static boolean needsTail(int length, float[] scores) {
        if (length < 2 * MIN || length > MAX) return false;
        float voice = speech(scores);
        if (voice < CONFIRM_BELOW) return false;
        float event = nonSpeech(scores);
        return event < MIXED_EVENT && (voice < .90f || event >= .003f);
    }

    static boolean tailEvent(float[] scores) {
        float voice = speech(scores);
        return voice >= 0 && voice < .5f && nonSpeech(scores) >= .25f;
    }

    // Index 13 is laughter. A small isolated score also occurs in ordinary
    // speech. Require support in a second time interval, not a word blacklist.
    static boolean needsHead(float[] whole, float[] tail) {
        if (speech(whole) < CONFIRM_BELOW) return false;
        float voice = speech(tail);
        return voice >= 0 && (voice < .45f || whole[13] >= .003f);
    }

    static boolean confirmedEvent(float[] whole, float[] head, float[] tail) {
        if (!needsHead(whole, tail)) return false;
        float left = speech(head);
        if (left < 0) return false;
        if (whole[13] >= .003f && (Math.max(head[13], tail[13]) >= .01f
                || (whole[13] >= .01f && Math.min(head[13], tail[13]) >= .002f))) return true;
        if (left >= .45f || speech(tail) >= .45f) return false;
        float a = nonSpeech(head), b = nonSpeech(tail);
        return Math.max(a, b) >= .05f && (nonSpeech(whole) >= .001f || Math.min(a, b) >= .02f);
    }

    // A fast periodicity test on an already normalized, non-overlapping scratch copy.
    // It never decides that speech is absent. Return false for invalid or silent inputs.
    static boolean irregular(float[] frame) {
        if (frame == null || frame.length != FRAME) return false;
        final int stride = 320; // 20 ms
        double[] energy = new double[48];
        double peak = 0;
        for (int i = 0; i < energy.length; ++i) {
            int start = i * stride;
            double power = 0;
            for (int j = 0; j < stride; j++) {
                double value = frame[start + j];
                power += value * value;
            }
            if (!Double.isFinite(power)) return false;
            energy[i] = power;
            peak = Math.max(peak, power);
        }
        if (peak <= 0) return false;
        int active = 0;
        for (double power : energy) if (power >= .025 * peak) active++;
        if (active < 3) return false;
        int periodic = 0;
        for (int i = 0; i < energy.length - 1; i++) {
            if (energy[i] < .025 * peak) continue;
            // Compare 22.5 ms with a delayed copy on a quarter-rate grid.
            int start = i * stride;
            double norm = 0;
            for (int j = start; j < start + 360; j += 4) {
                double v = frame[j];
                norm += v * v;
            }
            if (norm <= 1e-12) continue;
            for (int lag = 40; lag <= 280; lag += 4) {
                double dot = 0, other = 0;
                for (int j = start; j < start + 360; j += 4) {
                    double delayed = frame[j + lag];
                    dot += delayed * frame[j];
                    other += delayed * delayed;
                }
                if (dot > 0 && dot * dot >= .65 * .65 * norm * other) {
                    if (2 * ++periodic >= active) return false;
                    break;
                }
            }
        }
        return true;
    }

    static boolean splitBurst(float[] whole, float[] head, float[] tail) {
        float left = speech(head), right = speech(tail);
        if (speech(whole) < CONFIRM_BELOW || left < 0 || right < 0 || Math.max(left, right) >= .30f) return false;
        float a = nonSpeech(head), b = nonSpeech(tail);
        return Math.max(a, b) >= .25f || Math.min(a, b) >= .01f
            || (nonSpeech(whole) >= .01f && Math.max(a, b) >= .01f);
    }

    // Laughter, giggle and sobbing sometimes acquire speech-like pitch.
    // Low scores only qualify a patch for inspection. They never suppress the transcript.
    private static float vocalCue(float[] scores) {
        return Math.max(scores[13], Math.max(scores[15], scores[19]));
    }

    static boolean needsVocalCheck(int length, float[] whole) {
        if (length < 2 * MIN || length > MAX) return false;
        float voice = speech(whole);
        if (voice < CONFIRM_BELOW || event(whole)) return false;
        return whole[13] >= .003f || (voice < .95f && vocalCue(whole) >= .0002f);
    }

    static boolean repeatedVocalEvent(float[] whole, float[] head, float[] tail) {
        float voice = speech(whole), left = speech(head), right = speech(tail);
        if (voice < CONFIRM_BELOW || left < 0 || right < 0) return false;
        // A strong, different event beside a spoken word (for example a
        // breath before the word) cannot validate a weak laughter score.
        if (Math.max(nonSpeech(head), nonSpeech(tail)) >= .50f &&
                Math.max(vocalCue(head), vocalCue(tail)) < .10f) return false;
        float low = Math.min(left, right), high = Math.max(left, right);
        if (whole[13] >= .003f && Math.min(head[13], tail[13]) >= .001f
                && Math.max(head[13], tail[13]) >= .003f
                && (low < .45f || whole[13] >= .01f)) return true;
        if (voice >= .95f || vocalCue(whole) < .0002f) return false;
        float cue = Math.max(vocalCue(head), vocalCue(tail));
        return cue >= .10f || (high < .65f && low < .30f && cue >= .01f);
    }

    // Inspect a burst at two offsets. Short recordings are aligned to the start and end.
    // Longer ones shift the peak-energy window by one third. Only the classifier receives
    // zero padding. Never modify the recognizer's input, even if a caller passes an alias.
    static boolean edgeWindow(float[] pcm, int n, int start, boolean before, float[] frame) {
        if (pcm == null || frame == null || pcm == frame || frame.length != FRAME
                || n < 2 * MIN || n > MAX || n > pcm.length || start < 0 || start > Math.max(0, n - FRAME)) {
            return false;
        }
        int first = n < FRAME ? (before ? 0 : n - FRAME) : start + (before ? -FRAME / 3 : FRAME / 3);
        double sum = 0;
        for (int i = 0; i < FRAME; i++) {
            int j = first + i;
            float sample = j >= 0 && j < n ? pcm[j] : 0f;
            if (!Float.isFinite(sample)) return false;
            frame[i] = sample;
            sum += sample;
        }
        float mean = (float) (sum / FRAME), peak = 0;
        for (float sample : frame) peak = Math.max(peak, Math.abs(sample - mean));
        if (!(peak >= .0001f) || !Float.isFinite(peak)) return false;
        float gain = Math.min(256f, .3f / peak);
        for (int i = 0; i < FRAME; i++) frame[i] = (frame[i] - mean) * gain;
        return true;
    }

    // A single breath next to a clearly spoken word must not count as laughter.
    static boolean corroboratedHalves(float[] whole, float[] head, float[] tail) {
        float left = speech(head), right = speech(tail);
        if (speech(whole) < CONFIRM_BELOW || left < 0 || right < 0) return false;
        float high = Math.max(nonSpeech(head), nonSpeech(tail));
        if (Math.max(left, right) < .45f && high >= .05f && nonSpeech(whole) >= .001f) return true;
        return high < .50f && vocalCue(whole) >= .0005f
            && Math.min(vocalCue(head), vocalCue(tail)) >= .001f
            && Math.max(vocalCue(head), vocalCue(tail)) >= .01f
            && (Math.min(left, right) < .45f || vocalCue(whole) >= .002f);
    }

    static boolean acrossWindows(float[] head, float[] tail, float[] earlier, float[] later) {
        float h = speech(head), t = speech(tail), a = speech(earlier), b = speech(later);
        if (h < 0 || t < 0 || a < 0 || b < 0 || Math.min(a, b) >= .5f) return false;
        int hits = 0;
        float peak = 0;
        for (float[] view : new float[][]{head, tail, earlier, later}) {
            float event = nonSpeech(view);
            if (event >= .01f) hits++;
            peak = Math.max(peak, event);
        }
        return hits >= 2 && peak >= .025f;
    }

    private static boolean extraCheck(AssetManager assets, float[] frame, float[] whole,
            float[] pcm, int length, int start, int offset, boolean borderline, boolean vocal,
            boolean irregular, boolean compare, BooleanSupplier stop) {
        try {
            float[] tail = Model.run(assets, frame);
            if (borderline && tailEvent(tail)) return true;
            boolean original = (borderline || vocal || irregular) && needsHead(whole, tail);
            if ((!original && !vocal && !compare) || stop.getAsBoolean() || speech(tail) < 0) return false;
            if (!normalize(pcm, start, offset, frame) || stop.getAsBoolean()) return false;
            float[] head = Model.run(assets, frame);
            if (original && ((borderline && confirmedEvent(whole, head, tail))
                    || splitBurst(whole, head, tail))) return true;
            if (vocal && repeatedVocalEvent(whole, head, tail)) return true;
            if (!compare || stop.getAsBoolean() || speech(head) < 0) return false;
            if (corroboratedHalves(whole, head, tail)) return true;
            // Clear halves do not pay for two more model calls. Shifted windows overlap,
            // so require both an uncertain speech score and repeated event evidence.
            if (Math.min(speech(head), speech(tail)) >= .45f &&
                    Math.max(nonSpeech(head), nonSpeech(tail)) < .01f) return false;
            if (!edgeWindow(pcm, length, start, true, frame) || stop.getAsBoolean()) return false;
            float[] earlier = Model.run(assets, frame);
            if (stop.getAsBoolean() || !edgeWindow(pcm, length, start, false, frame)
                    || stop.getAsBoolean()) return false;
            float[] later = Model.run(assets, frame);
            return !stop.getAsBoolean() && acrossWindows(head, tail, earlier, later);
        } catch (Exception | LinkageError | OutOfMemoryError unavailable) {
            // Extra checks may add a preview. They cannot cancel recovery of a quiet word.
            return false;
        }
    }

    static void releaseIdle() {
        try { Model.release(); } catch (Exception | LinkageError ignored) {}
    }

    private static final class Model {
        private static OrtSession session;
        private static OrtSession load(OrtEnvironment env, AssetManager assets) throws IOException, OrtException {
            try (DataInputStream input = new DataInputStream(assets.open(ASSET));
                    OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
                byte[] bytes = new byte[MODEL_BYTES];
                input.readFully(bytes);
                if (input.read() != -1) throw new IOException("Unexpected event model size");
                options.setIntraOpNumThreads(2);
                options.setInterOpNumThreads(1);
                options.addConfigEntry("session.intra_op.allow_spinning", "0");
                options.setSessionLogLevel(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR);
                return env.createSession(bytes, options);
            }
        }

        static synchronized float[] run(AssetManager assets, float[] frame) throws IOException, OrtException {
            OrtEnvironment env = OrtEnvironment.getEnvironment();
            if (session == null) session = load(env, assets);
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(frame), new long[]{FRAME});
                    OrtSession.Result result = session.run(Collections.singletonMap("waveform", tensor))) {
                FloatBuffer buffer = ((OnnxTensor) result.get(0)).getFloatBuffer();
                if (buffer.remaining() != 46) return null;
                float[] scores = new float[46];
                buffer.get(scores);
                return scores;
            }
        }

        static synchronized void release() throws OrtException {
            OrtSession old = session;
            session = null;
            if (old != null) old.close();
        }
    }
}
