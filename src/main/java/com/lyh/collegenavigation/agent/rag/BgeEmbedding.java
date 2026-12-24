package com.lyh.collegenavigation.agent.rag;
import com.lyh.collegenavigation.common.Result;

import ai.onnxruntime.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** The offline index and query encoder use the same pinned BERT WordPiece model. */
@Component
public class BgeEmbedding {
    static final String QUERY_PREFIX = "为这个句子生成表示以用于检索相关文章：";
    private final Path directory;
    private final ObjectMapper json;
    private OrtSession session;
    private Map<String, Integer> vocabulary;
    private String model;

    public BgeEmbedding(ObjectMapper json, @Value("${backend.agent.embedding-dir:${college.home:${user.dir}}/data/models/bge-small-zh-v1.5}") String directory) {
        this.json = json;
        this.directory = Paths.get(directory);
    }

    private void open() throws IOException, OrtException {
        if (session != null) return;
        List<String> words = Files.readAllLines(directory.resolve("vocab.txt"));
        Map<String, Integer> ids = new HashMap<>();
        for (int i = 0; i < words.size(); i++) ids.put(words.get(i), i);
        if (!ids.containsKey("[CLS]") || !ids.containsKey("[SEP]") || !ids.containsKey("[UNK]")) throw new IOException("无效词表");
        String revision = json.readTree(directory.resolve("manifest.json").toFile()).path("revision").asText();
        if (!revision.matches("[0-9a-f]{40}")) throw new IOException("缺少模型版本");
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(2);
            options.setInterOpNumThreads(1);
            session = OrtEnvironment.getEnvironment().createSession(directory.resolve("model.onnx").toString(), options);
        }
        model = "bge-small-zh-v1.5-int8:" + revision;
        vocabulary = ids;
    }

    public synchronized Vector query(String question) {
        try {
            if (!Files.isRegularFile(directory.resolve("model.onnx"))) return null;
            open();
            long[] ids = tokenize(QUERY_PREFIX + question, vocabulary);
            long[] mask = new long[ids.length];
            Arrays.fill(mask, 1L);
            OrtEnvironment env = OrtEnvironment.getEnvironment();
            try (OnnxTensor input = OnnxTensor.createTensor(env, new long[][] {ids});
                 OnnxTensor attention = OnnxTensor.createTensor(env, new long[][] {mask});
                 OnnxTensor types = OnnxTensor.createTensor(env, new long[1][ids.length])) {
                Map<String, OnnxTensor> values = new HashMap<>();
                values.put("input_ids", input);
                values.put("attention_mask", attention);
                values.put("token_type_ids", types);
                try (OrtSession.Result result = session.run(values)) {
                    float[] output = ((float[][][]) result.get(0).getValue())[0][0];
                    double norm = 0;
                    for (float v : output) norm += v * v;
                    if (norm == 0 || !Double.isFinite(norm)) return null;
                    for (int i = 0; i < output.length; i++) output[i] /= Math.sqrt(norm);
                    return new Vector(model, output);
                }
            }
        } catch (IOException | OrtException | LinkageError e) {
            return null;
        }
    }

    static long[] tokenize(String text, Map<String, Integer> vocab) {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        text.codePoints().forEach(cp -> {
            int category = Character.getType(cp);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) flush(word, words);
            else if (cp != 0xfffd && category != Character.CONTROL && category != Character.FORMAT) {
                boolean chinese = cp >= 0x4e00 && cp <= 0x9fff || cp >= 0x3400 && cp <= 0x4dbf
                        || cp >= 0x20000 && cp <= 0x2ceaf || cp >= 0xf900 && cp <= 0xfaff;
                boolean punctuation = cp >= 33 && cp <= 47 || cp >= 58 && cp <= 64 || cp >= 91 && cp <= 96
                        || cp >= 123 && cp <= 126 || category == Character.CONNECTOR_PUNCTUATION
                        || category == Character.DASH_PUNCTUATION || category == Character.START_PUNCTUATION
                        || category == Character.END_PUNCTUATION || category == Character.OTHER_PUNCTUATION
                        || category == Character.INITIAL_QUOTE_PUNCTUATION || category == Character.FINAL_QUOTE_PUNCTUATION;
                if (chinese || punctuation) {
                    flush(word, words);
                    words.add(new String(Character.toChars(cp)));
                } else word.appendCodePoint(cp);
            }
        });
        flush(word, words);
        List<Integer> ids = new ArrayList<>();
        ids.add(vocab.get("[CLS]"));
        for (String token : words) {
            if (ids.size() == 511) break;
            List<Integer> pieces = new ArrayList<>();
            int start = 0;
            while (start < token.length() && token.codePointCount(0, token.length()) <= 100) {
                int end = token.length();
                Integer index = null;
                while (end > start) {
                    index = vocab.get((start == 0 ? "" : "##") + token.substring(start, end));
                    if (index != null) break;
                    end = token.offsetByCodePoints(end, -1);
                }
                if (index == null) break;
                pieces.add(index);
                start = end;
            }
            if (start < token.length()) ids.add(vocab.get("[UNK]"));
            else ids.addAll(pieces.subList(0, Math.min(pieces.size(), 511 - ids.size())));
        }
        ids.add(vocab.get("[SEP]"));
        return ids.stream().mapToLong(Integer::longValue).toArray();
    }

    private static void flush(StringBuilder word, List<String> words) {
        if (word.length() > 0) {
            words.add(word.toString());
            word.setLength(0);
        }
    }

    @PreDestroy
    public synchronized void close() throws OrtException {
        if (session != null) session.close();
    }

    static final class Vector {
        final String model;
        final float[] values;
        Vector(String model, float[] values) { this.model = model; this.values = values; }
    }
}

