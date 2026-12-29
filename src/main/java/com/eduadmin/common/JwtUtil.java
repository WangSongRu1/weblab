package com.eduadmin.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与解析工具 [B1]
 * 配置项：eduadmin.jwt.secret（HS256 密钥，至少 32 字节）、eduadmin.jwt.expiration（毫秒）
 */
@Component
public class JwtUtil {

    @Value("${eduadmin.jwt.secret}")
    private String secret;

    @Value("${eduadmin.jwt.expiration:86400000}")
    private long expiration;

    private SecretKey signKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发 Token：subject 为用户主键，附带 username / role / refId（学生或教师档案 id）
     */
    public String generateToken(Long userId, String username, String role, Long refId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .claim("refId", refId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiration))
                .signWith(signKey())
                .compact();
    }

    /**
     * 解析并校验 Token（签名错误或过期会抛出 JwtException）
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(signKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
