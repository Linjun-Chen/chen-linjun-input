// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.Predicate;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;

/** Native objects are owned by the voice worker thread. */
final class VoiceEngine {
    static final int RATE = 16000;
    static final String X_ASR = "x-asr";
    static final String PARAKEET = "parakeet-v2";
    static final String NUMBER_REVIEW = "number-review";
    private OfflineRecognizer recognizer;
    private String language = "";
    private File loadedDirectory;

    boolean isLoaded() { return recognizer != null; }
    boolean isLoaded(File directory, String requested) {
        return isLoaded() && loadedDirectory.equals(directory) && language.equals(requested);
    }

    void prepare(File directory, String requestedLanguage) throws IOException {
        if (isLoaded(directory, requestedLanguage)) return;
        prepare(directory, requestedLanguage, true);
    }

    private void prepare(File directory, String requestedLanguage, boolean normalize) throws IOException {
        close();
        OfflineRecognizerConfig config = new OfflineRecognizerConfig();
        OfflineModelConfig model = config.getModelConfig();
        model.setTokens(modelPath(directory, "tokens.txt"));
        model.setNumThreads(Math.min(4, Runtime.getRuntime().availableProcessors()));
        model.setProvider("cpu");
        config.getFeatConfig().setSampleRate(RATE);
        if (X_ASR.equals(requestedLanguage)) {
            model.setModelType("transducer");
            model.getTransducer().setEncoder(modelPath(directory, "encoder-epoch-99-avg-1.int8.onnx"));
            model.getTransducer().setDecoder(modelPath(directory, "decoder-epoch-99-avg-1.onnx"));
            model.getTransducer().setJoiner(modelPath(directory, "joiner-epoch-99-avg-1.int8.onnx"));
            config.setDecodingMethod("modified_beam_search");
        } else if (PARAKEET.equals(requestedLanguage)) {
            model.setModelType("nemo_transducer");
            model.getTransducer().setEncoder(modelPath(directory, "encoder.int8.onnx"));
            model.getTransducer().setDecoder(modelPath(directory, "decoder.int8.onnx"));
            model.getTransducer().setJoiner(modelPath(directory, "joiner.int8.onnx"));
            config.setDecodingMethod("greedy_search");
        } else if (NUMBER_REVIEW.equals(requestedLanguage)) {
            model.getZipformerCtc().setModel(modelPath(directory, "model.int8.onnx"));
        } else {
            model.getSenseVoice().setModel(modelPath(directory, "model.int8.onnx"));
            model.getSenseVoice().setLanguage(requestedLanguage);
            model.getSenseVoice().setUseInverseTextNormalization(normalize);
        }
        recognizer = new OfflineRecognizer(null, config);
        loadedDirectory = directory;
        language = requestedLanguage;
    }

    static boolean supportsNumberReview(String language, int frames) {
        int seconds = "en".equals(language) ? 12 : 18;
        return ("zh".equals(language) || "en".equals(language) || "auto".equals(language))
            && frames > 0 && frames <= seconds * RATE;
    }

    static boolean supportsLetterReview(int frames) {
        return frames > 0 && frames <= 8 * RATE;
    }

    static String decodeNumberReview(File directory, String language, float[] samples, boolean retryWithAdjustedTail,
            Predicate<String> corroborates) {
        boolean supported = X_ASR.equals(language) || PARAKEET.equals(language) ? supportsLetterReview(samples.length)
            : supportsNumberReview(NUMBER_REVIEW.equals(language) ? "zh" : language, samples.length);
        if (!supported) return "";
        VoiceEngine retry = new VoiceEngine();
        try {
            // An unconstrained second reading can recover numbers lost in English mode.
            retry.prepare(directory, "en".equals(language) ? "auto" : language, false);
            String heard = retry.decode(samples);
            if (retryWithAdjustedTail && !corroborates.test(heard)) {
                // A short silent tail can change how the transducer resolves a spoken letter.
                float[] adjusted = X_ASR.equals(language) ? Arrays.copyOf(samples, samples.length + RATE * 80 / 1000)
                    : SpeechCaptureBuffer.shortenQuietTail(samples, RATE);
                if (adjusted != samples) {
                    String alternative = retry.decode(adjusted);
                    if (corroborates.test(alternative)) return alternative;
                }
            }
            return heard;
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            Log.w(VoiceRuntime.TAG, "Spoken formula review unavailable: " + unavailable.getClass().getSimpleName());
            return "";
        } finally {
            retry.close();
        }
    }

    private static String modelPath(File directory, String name) throws IOException {
        File path = new File(directory, name);
        if (!path.isFile()) throw new IOException("Missing model file: " + name);
        return path.getAbsolutePath();
    }

    String decodeWithLanguageRecovery(File directory, float[] samples) {
        String original = decode(samples);
        if (!"auto".equals(language) || !mixedWithOtherScript(original)) {
            return original;
        }
        VoiceEngine retry = new VoiceEngine();
        try {
            retry.prepare(directory, "zh");
            String mandarin = retry.decode(samples);
            if (containsScript(mandarin, Character.UnicodeScript.HAN) && !containsOtherScript(mandarin)
                && (!containsScript(original, Character.UnicodeScript.LATIN)
                    || containsScript(mandarin, Character.UnicodeScript.LATIN))) {
                return mandarin;
            }
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            Log.w(VoiceRuntime.TAG, "Mixed speech recovery unavailable: " + unavailable.getClass().getSimpleName());
        } finally {
            retry.close();
        }
        return original;
    }

    private static boolean mixedWithOtherScript(String text) {
        return containsScript(text, Character.UnicodeScript.HAN) && containsOtherScript(text);
    }

    private static boolean containsScript(String text, Character.UnicodeScript script) {
        return text.codePoints().anyMatch(cp -> Character.isLetter(cp) && Character.UnicodeScript.of(cp) == script);
    }

    private static boolean containsOtherScript(String text) {
        return text.codePoints().anyMatch(cp -> {
            if (!Character.isLetter(cp)) return false;
            Character.UnicodeScript script = Character.UnicodeScript.of(cp);
            return script != Character.UnicodeScript.HAN && script != Character.UnicodeScript.LATIN
                && script != Character.UnicodeScript.COMMON && script != Character.UnicodeScript.INHERITED;
        });
    }

    String decode(float[] samples) {
        // A silent segment can otherwise produce a word in SenseVoice.
        boolean hasSignal = false;
        for (float sample : samples) {
            if (Math.abs(sample) > 1f / 32768f) {
                hasSignal = true;
                break;
            }
        }
        if (!hasSignal) return "";
        OfflineStream stream = recognizer.createStream();
        try {
            stream.acceptWaveform(samples, RATE);
            recognizer.decode(stream);
            String text = recognizer.getResult(stream).getText().trim()
                .replaceAll("<\\|[^|]*\\|>", "").trim();
            // Both decoders can add a full stop to a take with no recognized words.
            return ".".equals(text) || "。".equals(text) ? "" : text;
        } finally {
            stream.release();
        }
    }

    void close() {
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
            loadedDirectory = null;
        }
    }
}
