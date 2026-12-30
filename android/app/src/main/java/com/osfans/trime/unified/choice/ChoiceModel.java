// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;

/** Worker-confined. Each call scores one page, sharing the common prefixes within that page. */
final class ChoiceModel implements AutoCloseable {
    static final int GRAPH_BYTES = 8_220_336;
    private final SentenceBatch.Alphabet alphabet;
    private final MandarinChoices readings;
    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;

    ChoiceModel(LocalChoice.Source src) throws Exception {
        readings = new MandarinChoices(src.open("spellings.bin"));
        alphabet = new SentenceBatch.Alphabet(src.open("chars.bin"));
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions();
             InputStream stream = src.open("lm_step.ort")) {
            options.setIntraOpNumThreads(2);
            options.setInterOpNumThreads(1);
            options.setSessionLogLevel(OrtLoggingLevel.ORT_LOGGING_LEVEL_ERROR);
            options.addConfigEntry("session.intra_op.allow_spinning", "0");
            byte[] bytes = LocalChoice.graphBytes(stream);
            session = env.createSession(bytes, options);
        }
        // Resolve operators and allocate scratch memory off the typing thread.
        try {
            float[] first = infer(SentenceBatch.of(new String[]{"欢迎使用", "欢迎试用"}, 2, alphabet));
            if (first.length != 2 || !Float.isFinite(first[0]) || !Float.isFinite(first[1])) {
                throw new IOException("Unusable candidate scores");
            }
        } catch (Exception | LinkageError | OutOfMemoryError ex) {
            session.close();
            throw ex;
        }
    }

    MandarinChoices.Menu prepare(String schema, String raw, String[] texts) {
        return readings.prepare(schema, raw, texts);
    }

    private OnnxTensor empty(long... shape) throws OrtException {
        return OnnxTensor.createTensor(env, FloatBuffer.allocate(0), shape);
    }
    private OnnxTensor longs(long[] values, long... shape) throws OrtException {
        return OnnxTensor.createTensor(env, LongBuffer.wrap(values), shape);
    }

    private float[] infer(SentenceBatch batch) throws OrtException {
        if (batch == null) return new float[0];
        int n = batch.nodes.length, b = batch.lengths.length;
        // The graph accepts an empty cache. No history or previous editor state is retained.
        try (OnnxTensor kv = empty(6, 4, 0, 64); OnnxTensor h = empty(0, 256); OnnxTensor z = empty(0);
             OnnxTensor labels = longs(batch.nodes, n); OnnxTensor depth = longs(batch.positions, n);
             OnnxTensor mask = OnnxTensor.createTensor(env, ByteBuffer.wrap(batch.visible),
                     new long[]{n,n}, OnnxJavaType.BOOL);
             OnnxTensor chars = longs(batch.candidates, b, batch.width);
             OnnxTensor sources = longs(batch.steps, b, batch.width); OnnxTensor sizes = longs(batch.lengths, b)) {
            Map<String,OnnxTensor> feed = new HashMap<>();
            feed.put("cache_k", kv); feed.put("cache_v", kv);
            feed.put("cache_h", h); feed.put("cache_z", z);
            feed.put("nodes", labels); feed.put("positions", depth); feed.put("visible", mask);
            feed.put("candidates", chars); feed.put("steps", sources); feed.put("lengths", sizes);
            try (OrtSession.Result output = session.run(feed, Collections.singleton("scores"))) {
                FloatBuffer values = ((OnnxTensor) output.get(0)).getFloatBuffer();
                if (values.remaining() != b) return new float[0];
                float[] scores = new float[b];
                values.get(scores);
                return scores;
            }
        }
    }
    int hint(InitialsChoice shortlist) throws OrtException {
        return shortlist.choose(infer(SentenceBatch.forHint(shortlist, alphabet)));
    }

    int score(MandarinChoices.Menu menu) throws OrtException {
        return menu.choose(infer(SentenceBatch.of(menu.words, menu.count, alphabet)));
    }
    @Override public void close() throws OrtException { session.close(); }
}
