package com.lyh.collegenavigation.agent.rag;
import com.lyh.collegenavigation.agent.memory.AgentStore;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.nio.*;
import java.util.*;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Immutable, bounded MySQL index snapshot. No internet access during a consultation. */
@Service
public class KnowledgeSearch {
    private final JdbcTemplate database;
    private final BgeEmbedding embedding;
    private volatile List<Chunk> index;
    public KnowledgeSearch(JdbcTemplate database, BgeEmbedding embedding) {
        this.database = database;
        this.embedding = embedding;
    }

    private synchronized List<Chunk> index() {
        if (index == null) {
            index = Collections.unmodifiableList(database.query(
                "SELECT c.*,d.title,d.source_url,d.source_type,d.province,d.school,d.category,d.admission_year,d.published_at " +
                "FROM ai_knowledge_chunk c JOIN ai_knowledge_document d ON c.document_id=d.id WHERE d.admission_year=2025 ORDER BY c.id LIMIT 10000",
                (rs, n) -> {
                    Map<String, Object> source = AgentStore.map("id", rs.getString("id"), "title", rs.getString("title"),
                        "section", rs.getString("section_title"), "sourceUrl", rs.getString("source_url"),
                        "sourceType", rs.getString("source_type"), "province", rs.getString("province"),
                        "school", rs.getString("school"), "category", rs.getString("category"),
                        "year", rs.getInt("admission_year"), "publishedAt", rs.getString("published_at"),
                        "content", rs.getString("content"));
                    byte[] bytes = rs.getBytes("embedding");
                    float[] vector = new float[bytes.length / 4];
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(vector);
                    return new Chunk(source, rs.getString("embedding_model"), vector);
                }));
        }
        return index;
    }

    public Map<String, Object> status() {
        List<Chunk> chunks = index();
        return AgentStore.map("chunks", chunks.size(), "documents", chunks.stream()
            .map(c -> c.source.get("id").toString().replaceFirst("-[0-9]+$", "")).distinct().count());
    }

    public Map<String,Object> search(String question, String province, String school) {
        return search(question, province, school, question);
    }

    public Map<String,Object> search(String question, String province, String school, String userQuestion) {
        final String scopeProvince=normProvince(province); final String scopeSchool=school==null?"":school.trim();
        List<Chunk> pool = index().stream().filter(c -> scopeSchool.isEmpty()
            ? c.school.isEmpty() && (scopeProvince.isEmpty() ? c.province.isEmpty() : c.province.isEmpty() || scopeProvince.equals(c.province))
            : scopeSchool.equals(c.school)).collect(Collectors.toList());
        Map<String,Integer> terms = tokenize(question);
        Map<String,Integer> df = new HashMap<>();
        double average = pool.stream().mapToInt(c -> c.length).average().orElse(1);
        for (Chunk chunk : pool) for (String term : terms.keySet())
            if (chunk.tokens.containsKey(term)) df.merge(term, 1, Integer::sum);
        Map<Chunk, Double> lexical = new HashMap<>();
        for (Chunk c : pool) {
            double rank = 0;
            for (String term : terms.keySet()) {
                int frequency = c.tokens.getOrDefault(term,0);
                if (frequency == 0) continue;
                int documentFrequency = df.get(term);
                double weight = Math.log(1 + (pool.size() - documentFrequency + .5)/(documentFrequency + .5));
                rank += weight * frequency * 2.2 / (frequency + 1.2 * (.25 + .75*c.length/average));
            }
            if (rank > 0) lexical.put(c,rank);
        }
        BgeEmbedding.Vector query = pool.isEmpty() ? null : embedding.query(question);
        Map<Chunk,Double> semantic = new HashMap<>();
        if (query != null) for (Chunk c : pool) {
            if (!query.model.equals(c.model) || c.vector.length != query.values.length) continue;
            double cosine = 0;
            for (int i=0;i<c.vector.length;i++) cosine += c.vector[i] * query.values[i];
            if (cosine >= .52) semantic.put(c,cosine);
        }
        Map<Chunk,Double> fused = new HashMap<>();
        fuse(lexical, fused, 1.2);
        fuse(semantic, fused, 1);
        if (scopeSchool.isEmpty()) {
            // Find explicit quota clauses even if BM25/BGE ranked descriptive mentions above them.
            Map<Chunk,Double> quotas = new HashMap<>();
            if (QUOTA_QUESTION.matcher(userQuestion).find() || QUOTA_QUESTION.matcher(question).find()) {
                for (Chunk chunk : pool) {
                    double score = quotaEvidence(chunk, userQuestion, scopeProvince);
                    if (score == 0 && requestedBatch(userQuestion) == null) score = quotaEvidence(chunk, question, scopeProvince);
                    if (score > 0) quotas.put(chunk, score + lexical.getOrDefault(chunk, 0.0) / 1000);
                }
                fuse(quotas, fused, 2);
            }
            fused.replaceAll((chunk,score) -> policyWeight(chunk,userQuestion,scopeProvince)*score);
        }
        List<Map<String, Object>> hits = new ArrayList<>();
        Map<String,Integer> perDocument = new HashMap<>();
        for (Chunk c : ranked(fused, c0 -> fused.get(c0))) {
            String doc = c.id.replaceFirst("-[0-9]+$", "");
            if (perDocument.getOrDefault(doc,0) >= 2) continue;
            hits.add(c.source);
            perDocument.merge(doc,1,Integer::sum);
            if (hits.size() == 6) break;
        }
        boolean compatible = query != null && pool.stream().anyMatch(c -> query.model.equals(c.model));
        return AgentStore.map("mode", compatible ? "BM25 + BGE + RRF" : "BM25", "sources", hits,
                              "notice", hits.isEmpty() ? "知识库中未检索到适用资料" : "以原文适用范围为准");
    }

    private static final Pattern QUOTA_QUESTION = Pattern.compile("(?:多少|几个|几项|多少组|填几个|最多|能填几|可填几).{0,14}志愿|志愿.{0,12}(?:数量|上限|多少|几个|个数)|(?:数量|上限).{0,5}志愿");
    private static final Pattern QUOTA_CLAUSE = Pattern.compile("(?:设置|设有|可(?:以)?填报|可(?:以)?填|最多可填报)\\s*([0-9０-９一二三四五六七八九十百]+\\s*(?:个|组|项)[^。；;]{0,18}?志愿)");
    private static final Pattern BATCH_CLAUSE = Pattern.compile("^(?:[0-9]+[.、]\\s*)?((?:高职(?:专科)?|专科|本科)(?:提前)?批)");
    private static final Pattern BATCH_NAME = Pattern.compile("(?:高职(?:专科)?|专科|本科)(?:提前)?批");

    private static String normalizeBatch(String text) {
        return text.replaceAll("[（()）\\s]", "").replace("批次", "批");
    }

    private static String batchKey(String batch) {
        return batch.startsWith("高职") ? batch.replaceFirst("^高职(?:专科)?", "专科") : batch;
    }

    private static String requestedBatch(String question) {
        java.util.regex.Matcher matches = BATCH_NAME.matcher(normalizeBatch(question));
        String batch = null;
        while (matches.find()) {
            String key = batchKey(matches.group());
            if (batch != null && !batch.equals(key)) return null;
            batch = key;
        }
        return batch;
    }

    private static double quotaEvidence(Chunk chunk, String question, String province) {
        return quotaClaims(chunk.source, question, province, false).values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    // Extract evidence from the displayed text, not from a province-to-number lookup table.
    static Map<String,Integer> quotaClaims(Map<String,Object> source, String question, String province, boolean explicitScope) {
        Map<String,Integer> claims = new LinkedHashMap<>();
        String batch = requestedBatch(question);
        if (batch == null || (!normProvince(province).isEmpty() && !normProvince(province).equals(normProvince(source.get("province").toString())))) return claims;
        String title = source.get("title").toString(), section = source.get("section").toString();
        if (title.contains("征集") != question.contains("征集")) return claims;
        String expected = question.contains("体育") ? "体育类" : question.contains("艺术") ? "艺术类" : "普通类";
        String scope = scope(section, scope(title, ""));
        Pattern segment = Pattern.compile("^[A-Za-z]段");
        java.util.regex.Matcher requestedSegment = Pattern.compile("([A-Za-z]段)").matcher(question);
        String part = requestedSegment.find() ? requestedSegment.group(1) : "";
        for (String raw : source.get("content").toString().split("\\R")) {
            String line = normalizeBatch(raw);
            scope = scope(raw.trim(), scope);
            if (!scope.isEmpty() && !scope.equals(expected)) continue;
            if (scope.isEmpty() && (explicitScope || !expected.equals("普通类"))) continue;
            java.util.regex.Matcher clause = BATCH_CLAUSE.matcher(line);
            if (!clause.find() || !batch.equals(batchKey(clause.group(1)))) continue;
            java.util.regex.Matcher actualSegment = segment.matcher(line.substring(clause.end()));
            String actualPart = actualSegment.find() ? actualSegment.group() : "";
            if (!part.equalsIgnoreCase(actualPart)) continue;
            java.util.regex.Matcher quota = QUOTA_CLAUSE.matcher(raw);
            if (quota.find()) claims.merge(quota.group(1), scope.isEmpty() ? 1 : 2, Math::max);
        }
        return claims;
    }

    public static String missingQuotaCitation(String question, String answer, Collection<Map<String,Object>> sources) {
        if (!QUOTA_QUESTION.matcher(question).find()) return "";
        Map<String,Integer> matching = new LinkedHashMap<>();
        for (Map<String,Object> source : sources) {
            String province = source.get("province").toString();
            if (province.isEmpty() || !question.contains(province) || !question.contains("2025") || !Integer.valueOf(2025).equals(source.get("year"))) continue;
            for (String claim : quotaClaims(source, question, province, true).keySet()) {
                matching.putIfAbsent(claim, (Integer)source.get("number"));
            }
        }
        if (matching.size() != 1) return "";
        Map.Entry<String,Integer> evidence = matching.entrySet().iterator().next();
        String clean = normalizeBatch(answer.replace("**", ""));
        String claim = normalizeBatch(evidence.getKey());
        if (!Pattern.compile("(?<![0-9])" + Pattern.quote(claim)).matcher(clean).find()) return "";
        for (Map<String,Object> source : sources) {
            if (clean.contains("[" + source.get("number") + "]") && Integer.valueOf(2025).equals(source.get("year"))
                && question.contains(source.get("province").toString()) && !source.get("province").toString().isEmpty()
                && quotaClaims(source, question, source.get("province").toString(), true).containsKey(evidence.getKey())) return "";
        }
        return "\n\n官方条款：" + evidence.getKey() + "[" + evidence.getValue() + "]。";
    }

    private static String scope(String text, String fallback) {
        for (String label : Arrays.asList("普通类", "艺术类", "体育类")) {
            if (text.startsWith(label) || text.matches("^[（(][一二三四五六七八九十]+[）)]\\s*" + label + ".*")) return label;
        }
        return fallback;
    }

    private static String normProvince(String province) {
        return province==null?"":province.trim().replaceAll("(壮族自治区|回族自治区|维吾尔自治区|自治区|省|市)$","");
    }

    private static double policyWeight(Chunk chunk,String question,String province) {
        String title=chunk.source.get("title").toString();
        if (title.contains("征集志愿") && !question.contains("征集")) return .55;
        if (title.contains("体育类") && !question.contains("体育")) return .65;
        if (title.contains("艺术类") && !question.contains("艺术")) return .65;
        if (!province.isEmpty() && !province.equals(chunk.province)) return .80;
        if (title.matches(".*(规定|实施办法|实施方案|控制分数线).*")) return 1.16;
        return 1;
    }

    private static void fuse(Map<Chunk,Double> raw, Map<Chunk,Double> fused,double weight) {
        List<Chunk> ordered = ranked(raw, c -> raw.get(c));
        for (int i=0;i<Math.min(30,ordered.size());i++) fused.merge(ordered.get(i),weight/(60+i+1),Double::sum);
    }

    private static List<Chunk> ranked(Map<Chunk,Double> scores, ToDoubleFunction<Chunk> score) {
        return scores.keySet().stream().sorted(Comparator.comparingDouble(score).reversed()
            .thenComparing(c -> c.id)).collect(Collectors.toList());
    }

    static Map<String,Integer> tokenize(String text) {
        Map<String,Integer> out = new HashMap<>();
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (word.isEmpty()) continue;
            if (word.matches("[a-z0-9]+")) out.merge(word,1,Integer::sum);
            else for (int i=0;i<word.length();i++) {
                out.merge(word.substring(i,i+1),1,Integer::sum);
                if(i+1<word.length()) out.merge(word.substring(i,i+2),1,Integer::sum);
            }
        }
        return out;
    }

    private static final class Chunk {
        final Map<String,Object> source;
        final String id, province, school, model;
        final float[] vector;
        final Map<String,Integer> tokens;
        final int length;
        Chunk(Map<String,Object> source,String model,float[] vector) {
            this.source=Collections.unmodifiableMap(source);
            id=(String)source.get("id");province=(String)source.get("province");school=(String)source.get("school");
            this.model=model;this.vector=vector;
            tokens=tokenize(source.get("title")+" "+source.get("section")+" "+source.get("content"));
            length=tokens.values().stream().mapToInt(i->i).sum();
        }
    }
}

