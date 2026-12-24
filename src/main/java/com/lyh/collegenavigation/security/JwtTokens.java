package com.lyh.collegenavigation.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;

/** Small HS256 implementation: no role is trusted from token claims. */
@Component
public class JwtTokens {
    private final byte[] key;
    private final long lifetime;
    private final ObjectMapper json;
    public JwtTokens(ObjectMapper json, @Value("${backend.jwt.secret:}") String secret,
                     @Value("${backend.jwt.secret-file:${college.home:${user.dir}}/runtime/config/jwt-secret.key}") String file,
                     @Value("${backend.jwt.ttl-seconds:7200}") long lifetime) throws Exception {
        this.json=json;this.lifetime=lifetime;
        if(lifetime<1)throw new IllegalArgumentException("JWT有效期必须为正数");
        if(!secret.isEmpty()) key=secret.getBytes(StandardCharsets.UTF_8);
        else {
            Path path=Paths.get(file);Files.createDirectories(path.toAbsolutePath().getParent());
            if(!Files.exists(path)) {
                byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
                try {Files.write(path,Base64.getEncoder().encode(bytes),StandardOpenOption.CREATE_NEW);}
                catch(FileAlreadyExistsException ignored) { /* another process created it */ }
            }
            key=Base64.getDecoder().decode(new String(Files.readAllBytes(path),StandardCharsets.UTF_8).trim());
        }
        if(key.length<32)throw new IllegalArgumentException("JWT密钥至少32字节");
    }
    public long expiresIn(){return lifetime;}
    public String issue(String username) {
        try {
            long now=Instant.now().getEpochSecond();
            Map<String,Object> body=new LinkedHashMap<>();body.put("iss","college-navigation");body.put("sub",username);body.put("iat",now);body.put("exp",now+lifetime);
            String content=encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8))+"."+encode(json.writeValueAsBytes(body));
            return content+"."+encode(sign(content));
        } catch(Exception e){throw new IllegalStateException("无法签发登录凭证",e);}
    }
    public String subject(String token) {
        try {
            if(token==null||token.length()>4096)throw new IllegalArgumentException();
            String[] parts=token.split("\\.",-1);if(parts.length!=3)throw new IllegalArgumentException();
            if(!MessageDigest.isEqual(sign(parts[0]+"."+parts[1]),Base64.getUrlDecoder().decode(parts[2])))throw new IllegalArgumentException();
            JsonNode header=json.readTree(Base64.getUrlDecoder().decode(parts[0]));
            JsonNode body=json.readTree(Base64.getUrlDecoder().decode(parts[1]));
            long now=Instant.now().getEpochSecond();
            if(!"HS256".equals(header.path("alg").asText())||!"JWT".equals(header.path("typ").asText())||!"college-navigation".equals(body.path("iss").asText())
                ||!body.path("exp").isIntegralNumber()||body.path("exp").asLong()<=now||!body.path("iat").isIntegralNumber()||body.path("iat").asLong()>now
                ||!body.path("sub").isTextual()||body.path("sub").asText().trim().isEmpty())throw new IllegalArgumentException();
            return body.path("sub").asText();
        }catch(Exception e){throw new IllegalArgumentException("登录凭证无效或已过期");}
    }
    private byte[] sign(String content)throws Exception {Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII));}
    private static String encode(byte[] bytes){return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
}
