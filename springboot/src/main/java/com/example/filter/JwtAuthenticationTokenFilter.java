package com.example.filter;

import com.example.entity.SecurityUser;
import com.example.utils.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * JWT身份认证过滤器
 * 
 * 功能:
 * 1. 从HTTP请求头中提取JWT Token
 * 2. 验证Token是否有效
 * 3. 从Redis中获取用户信息
 * 4. 将用户信息加载到Spring Security上下文
 * 
 * 执行时机:每次HTTP请求之前
 */
@Component
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthenticationTokenFilter.class);

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired(required = false)
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 过滤器核心方法
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        // 1. 从请求头中获取Token
        String token = extractToken(request);

        // 2. 如果没有Token或已经认证过,直接放行
        if (token == null || SecurityContextHolder.getContext().getAuthentication() != null) {
            chain.doFilter(request, response);
            return;
        }

        try {
            // 3. 验证Token是否有效
            if (!jwtUtil.validateToken(token)) {
                logger.warn("Token无效或已过期");
                chain.doFilter(request, response);
                return;
            }

            // 4. 从Token中获取用户ID
            Integer userId = jwtUtil.getUserIdFromToken(token);
            String role = jwtUtil.getRoleFromToken(token);
            
            if (userId == null || role == null) {
                logger.warn("Token中没有用户ID或角色信息");
                chain.doFilter(request, response);
                return;
            }

            logger.info("JWT过滤器 - userId: {}, role: {}", userId, role);

            // 5. 从Redis中获取用户信息
            String redisKey = "token:" + role + ":" + userId;
            String userJson = redisTemplate.opsForValue().get(redisKey);
            
            if (userJson == null) {
                logger.warn("Redis中没有找到用户信息,可能Token已过期,key: {}", redisKey);
                chain.doFilter(request, response);
                return;
            }

            // 6. 反序列化用户信息
            SecurityUser securityUser = objectMapper.readValue(userJson, SecurityUser.class);
            logger.info("从Redis加载用户: {}", securityUser);

            // 7. 创建Authentication对象并设置到SecurityContext
            UsernamePasswordAuthenticationToken authentication = 
                new UsernamePasswordAuthenticationToken(
                    securityUser,
                    null,
                    securityUser.getAuthorities()
                );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            
            // 8. 设置到Security上下文
            SecurityContextHolder.getContext().setAuthentication(authentication);
            
            logger.info("用户认证成功,已设置到SecurityContext: {}", securityUser.getUsername());

            // 9. 刷新Token在Redis中的过期时间(续期)
            redisTemplate.expire(redisKey, 24, TimeUnit.HOURS);

        } catch (Exception e) {
            logger.error("JWT过滤器异常: ", e);
        }

        // 10. 放行请求
        chain.doFilter(request, response);
    }

    /**
     * 从请求头中提取Token
     * 
     * 支持两种方式:
     * 1. Authorization: Bearer <token>
     * 2. token: <token>
     */
    private String extractToken(HttpServletRequest request) {
        // 方式1: Authorization header
        String bearerToken = request.getHeader("Authorization");
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }

        // 方式2: token header
        String token = request.getHeader("token");
        if (token != null && !token.isEmpty()) {
            return token;
        }

        return null;
    }
}
