package com.lyh.collegenavigation.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huaban.analysis.jieba.JiebaSegmenter;
import com.huaban.analysis.jieba.WordDictionary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import javax.annotation.PostConstruct;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
/** JVM inference over the original sklearn MultinomialNB weights; no subprocess or pickle at runtime. */
@Service
public class SentimentService {
    public static class Model {
        public int[] classes;
        public Map<String,Integer> vocabulary;
        public double[] logPrior;
        public double[][] logLikelihood;
    }
    private Model model;
    private final Set<String> stopwords=new HashSet<>();
    private final ThreadLocal<JiebaSegmenter> segmenter=ThreadLocal.withInitial(JiebaSegmenter::new);
    private static final Pattern CLEAN=Pattern.compile("[^\\u4e00-\\u9fa5^a-z^A-Z]");
    private static final Pattern TOKEN=Pattern.compile("[\\p{L}\\p{N}_]{2,}");
    @PostConstruct
    public void initialize() throws IOException {
        try(InputStream input=new ClassPathResource("sentiment/model.json").getInputStream()) {
            model=new ObjectMapper().readValue(input,Model.class);
        }
        if(model.classes.length!=model.logPrior.length || model.logLikelihood.length!=model.classes.length)
            throw new IOException("Invalid sentiment model dimensions");
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(new ClassPathResource("sentiment/stopwords.txt").getInputStream(),StandardCharsets.UTF_8))) {
            String line; while((line=reader.readLine())!=null) stopwords.add(line.trim());
        }
        // Jieba's user-dictionary API accepts a Path. Materialize this small classpath file only during startup.
        Path dictionary=Files.createTempFile("college-sentiment-", ".dict");
        try(InputStream input=new ClassPathResource("sentiment/userdict.txt").getInputStream()) {
            Files.copy(input,dictionary,StandardCopyOption.REPLACE_EXISTING);
            WordDictionary.getInstance().loadUserDict(dictionary);
        } finally { Files.deleteIfExists(dictionary); }
    }
    public int predict(String text) {
        if(text==null || text.trim().isEmpty() || text.codePointCount(0,text.length())>200)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"评论长度应为1至200个字符");
        return predictNormalized(normalize(text));
    }
    public String normalize(String text) {
        String cleaned=CLEAN.matcher(text).replaceAll("");
        StringBuilder normalized=new StringBuilder();
        for(String word:segmenter.get().sentenceProcess(cleaned)) if(!stopwords.contains(word)) normalized.append(word);
        return normalized.toString();
    }
    public int predictNormalized(String text) {
        double[] scores=model.logPrior.clone();
        Matcher matcher=TOKEN.matcher(text.toLowerCase(Locale.ROOT));
        while(matcher.find()) {
            Integer feature=model.vocabulary.get(matcher.group());
            if(feature!=null) for(int c=0;c<scores.length;c++) scores[c]+=model.logLikelihood[c][feature];
        }
        int best=0; for(int i=1;i<scores.length;i++) if(scores[i]>scores[best]) best=i;
        return model.classes[best];
    }
    public boolean isReady() { return model!=null; }
}
