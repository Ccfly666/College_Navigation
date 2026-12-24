package com.lyh.collegenavigation.security;

import org.springframework.stereotype.Component;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class Passwords {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);
    public static boolean isHash(String value) {
        return value != null && value.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");
    }
    public String encode(String raw) {
        if (raw == null || raw.length() < 6 || raw.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("新密码至少6个字符，且UTF-8长度不得超过72字节");
        return encoder.encode(raw);
    }
    public boolean matches(String raw, String hash) {
        return raw != null && raw.getBytes(StandardCharsets.UTF_8).length <= 72 && isHash(hash) && encoder.matches(raw, hash);
    }
}
