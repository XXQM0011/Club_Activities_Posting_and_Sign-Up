package com.club.platform.security;

import com.club.platform.common.BusinessException;
import com.club.platform.common.ResultCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

/**
 * JWT 工具类（JJWT 0.12.x API）
 */
@Slf4j
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expire;

    public JwtUtil(@Value("${club.jwt.secret}") String secret,
                   @Value("${club.jwt.expire}") long expire) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expire = expire;
    }

    /**
     * 签发 token
     */
    public String generateToken(Long userId, String username, List<String> roles, List<String> perms) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("roles", roles)
                .claim("perms", perms)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expire))
                .signWith(key)
                .compact();
    }

    /**
     * 解析 token，失败抛业务异常
     */
    public LoginUser parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Long userId = Long.valueOf(claims.getSubject());
            String username = claims.get("username", String.class);
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            @SuppressWarnings("unchecked")
            List<String> perms = claims.get("perms", List.class);
            return LoginUser.of(userId, username, roles, perms);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("token 解析失败: {}", e.getMessage());
            throw new BusinessException(ResultCode.TOKEN_INVALID);
        }
    }

    /**
     * 获取过期秒数（供前端刷新倒计时使用）
     */
    public long getExpireSeconds() {
        return expire / 1000;
    }
}
