package com.example.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTCreator;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT工具类
 * 用于生成、验证和解析JWT Token
 */
@Component
public class JwtUtil {

    /**
     * JWT密钥，从配置文件中读取
     */
    @Value("${jwt.secret:bank-training-system-jwt-secret-key-2024}")
    private String secret;

    /**
     * Token有效期（秒），从配置文件中读取，默认24小时
     */
    @Value("${jwt.expiration:86400}")
    private Long expiration;

    /**
     * 生成JWT Token
     * 
     * @param userId 用户ID
     * @param username 用户名
     * @param role 用户角色（ADMIN/EMPLOYEE）
     * @return JWT Token字符串
     */
    public String generateToken(Integer userId, String username, String role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("username", username);
        claims.put("role", role);
        return createToken(claims);
    }

    /**
     * 创建Token
     * 
     * @param claims 载荷信息
     * @return JWT Token字符串
     */
    private String createToken(Map<String, Object> claims) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration * 1000);

        JWTCreator.Builder builder = JWT.create();
        
        // 添加载荷信息
        claims.forEach((key, value) -> {
            if (value instanceof String) {
                builder.withClaim(key, (String) value);
            } else if (value instanceof Integer) {
                builder.withClaim(key, (Integer) value);
            } else if (value instanceof Long) {
                builder.withClaim(key, (Long) value);
            }
        });

        return builder
                .withIssuedAt(now) // 签发时间
                .withExpiresAt(expiryDate) // 过期时间
                .sign(Algorithm.HMAC256(secret)); // 使用HMAC256算法签名
    }

    /**
     * 验证Token是否有效
     * 
     * @param token JWT Token
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        try {
            DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                    .build()
                    .verify(token);
            return !isTokenExpired(jwt);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 判断Token是否过期
     * 
     * @param jwt 解码后的JWT
     * @return 是否过期
     */
    private boolean isTokenExpired(DecodedJWT jwt) {
        return jwt.getExpiresAt().before(new Date());
    }

    /**
     * 从Token中获取用户ID
     * 
     * @param token JWT Token
     * @return 用户ID
     */
    public Integer getUserIdFromToken(String token) {
        try {
            DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                    .build()
                    .verify(token);
            return jwt.getClaim("userId").asInt();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从Token中获取用户名
     * 
     * @param token JWT Token
     * @return 用户名
     */
    public String getUsernameFromToken(String token) {
        try {
            DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                    .build()
                    .verify(token);
            return jwt.getClaim("username").asString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从Token中获取用户角色
     * 
     * @param token JWT Token
     * @return 用户角色
     */
    public String getRoleFromToken(String token) {
        try {
            DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                    .build()
                    .verify(token);
            return jwt.getClaim("role").asString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 解析Token获取所有信息
     * 
     * @param token JWT Token
     * @return 包含用户信息的Map
     */
    public Map<String, Object> parseToken(String token) {
        try {
            DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                    .build()
                    .verify(token);
            
            Map<String, Object> claims = new HashMap<>();
            claims.put("userId", jwt.getClaim("userId").asInt());
            claims.put("username", jwt.getClaim("username").asString());
            claims.put("role", jwt.getClaim("role").asString());
            claims.put("issuedAt", jwt.getIssuedAt());
            claims.put("expiresAt", jwt.getExpiresAt());
            
            return claims;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取Token剩余有效时间（秒）
     * 
     * @param token JWT Token
     * @return 剩余有效时间（秒），如果Token无效返回-1
     */
    public long getRemainingTime(String token) {
        try {
            DecodedJWT jwt = JWT.require(Algorithm.HMAC256(secret))
                    .build()
                    .verify(token);
            
            long expiresTime = jwt.getExpiresAt().getTime();
            long currentTime = System.currentTimeMillis();
            
            return (expiresTime - currentTime) / 1000;
        } catch (Exception e) {
            return -1;
        }
    }
}
