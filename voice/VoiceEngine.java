// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.res.AssetManager;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;

/** Native objects are owned by the voice worker thread. */
final class VoiceEngine {
    static final int RATE = 16000;
    private static final String MODEL = "speech/model.int8.onnx";
    private OfflineRecognizer recognizer;
    private String language = "";
    private String backend = "";

    boolean isLoaded() { return recognizer != null; }
    boolean isLoaded(String requested) { return isLoaded() && language.equals(requested); }

    static String name(AssetManager assets) throws IOException {
        try (InputStream stream = assets.open("speech/engine.txt")) {
            byte[] buffer = new byte[52];
            int count = stream.read(buffer);
            if (count <= 0) throw new IOException("语音包缺少模型信息");
            return new String(buffer, 0, count, StandardCharsets.UTF_8).trim();
        }
    }

    void prepare(AssetManager assets) throws IOException {
        prepare(assets, "auto");
    }

    void prepare(AssetManager assets, String requestedLanguage) throws IOException {
        if (isLoaded(requestedLanguage)) return;
        close();
        OfflineRecognizerConfig config = new OfflineRecognizerConfig();
        OfflineModelConfig model = config.getModelConfig();
        model.setTokens("speech/tokens.txt");
        model.setNumThreads(Math.min(4, Runtime.getRuntime().availableProcessors()));
        model.setProvider("cpu");
        config.getFeatConfig().setSampleRate(RATE);
        String modelName = name(assets);
        switch (modelName) {
            case "sensevoice":
                model.getSenseVoice().setModel(MODEL);
                model.getSenseVoice().setLanguage(requestedLanguage);
                model.getSenseVoice().setUseInverseTextNormalization(true);
                break;
            case "paraformer":
                model.getParaformer().setModel(MODEL);
                break;
            default:
                throw new IOException("未知的语音模型");
        }
        recognizer = new OfflineRecognizer(assets, config);
        language = requestedLanguage;
        backend = modelName;
    }

    String decodeWithLanguageRecovery(AssetManager assets, float[] samples) {
        String original = decode(samples);
        if (!"auto".equals(language) || !"sensevoice".equals(backend) || !mixedWithOtherScript(original)) {
            return original;
        }
        VoiceEngine retry = new VoiceEngine();
        try {
            retry.prepare(assets, "zh");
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
            return recognizer.getResult(stream).getText().trim()
                .replaceAll("<\\|[^|]*\\|>", "").trim();
        } finally {
            stream.release();
        }
    }

    void close() {
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
        }
    }
}
