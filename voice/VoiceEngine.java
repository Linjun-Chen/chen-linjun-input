// SPDX-License-Identifier: MIT
package local.rime.voice;

import android.content.res.AssetManager;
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
        String backend = name(assets);
        switch (backend) {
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
