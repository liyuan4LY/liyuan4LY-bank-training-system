package com.example.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * EmailService 单元测试
 * 测试验证码生成、验证、过期等功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("邮件服务测试")
class EmailServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private EmailService emailService;

    private static final String EMAIL = "test@example.com";
    private static final String KEY = "verification:" + EMAIL;

    @BeforeEach
    void setUp() {
    }

    /**
     * 测试发送验证码
     */
    @Test
    @DisplayName("发送验证码成功")
    void testSendVerificationCode() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        doNothing().when(valueOperations).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));

        String code = emailService.sendVerificationCode(EMAIL);

        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(code.matches("\\d{6}")); // 验证是6位数字
        verify(valueOperations, times(1)).set(eq(KEY), eq(code), eq(5L), eq(TimeUnit.MINUTES));
    }

    /**
     * 测试验证码验证成功
     */
    @Test
    @DisplayName("验证码验证成功")
    void testVerifyCodeSuccess() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String code = "123456";
        when(valueOperations.get(KEY)).thenReturn(code);
        when(redisTemplate.delete(KEY)).thenReturn(true);

        boolean result = emailService.verifyCode(EMAIL, code);

        assertTrue(result);
        verify(valueOperations, times(1)).get(KEY);
        verify(redisTemplate, times(1)).delete(KEY);
    }

    /**
     * 测试验证码验证失败 - 验证码不存在
     */
    @Test
    @DisplayName("验证失败-验证码不存在")
    void testVerifyCodeNotFound() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn(null);

        boolean result = emailService.verifyCode(EMAIL, "123456");

        assertFalse(result);
        verify(valueOperations, times(1)).get(KEY);
        verify(redisTemplate, never()).delete(KEY);
    }

    /**
     * 测试验证码验证失败 - 验证码错误
     */
    @Test
    @DisplayName("验证失败-验证码错误")
    void testVerifyCodeWrong() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn("123456");

        boolean result = emailService.verifyCode(EMAIL, "654321");

        assertFalse(result);
        verify(valueOperations, times(1)).get(KEY);
        verify(redisTemplate, never()).delete(KEY);
    }

    /**
     * 测试检查验证码是否存在
     */
    @Test
    @DisplayName("检查验证码存在")
    void testHasValidCode() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn("123456");

        boolean result = emailService.hasValidCode(EMAIL);

        assertTrue(result);
        verify(valueOperations, times(1)).get(KEY);
    }

    /**
     * 测试检查验证码不存在
     */
    @Test
    @DisplayName("检查验证码不存在")
    void testHasNoValidCode() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(KEY)).thenReturn(null);

        boolean result = emailService.hasValidCode(EMAIL);

        assertFalse(result);
        verify(valueOperations, times(1)).get(KEY);
    }

    /**
     * 测试删除验证码
     */
    @Test
    @DisplayName("删除验证码")
    void testDeleteCode() {
        when(redisTemplate.delete(KEY)).thenReturn(true);

        emailService.deleteCode(EMAIL);

        verify(redisTemplate, times(1)).delete(KEY);
    }

    /**
     * 测试获取验证码过期时间
     */
    @Test
    @DisplayName("获取验证码过期时间")
    void testGetExpireTime() {
        when(redisTemplate.getExpire(KEY, TimeUnit.SECONDS)).thenReturn(300L);

        Long expireTime = emailService.getExpireTime(EMAIL);

        assertNotNull(expireTime);
        assertEquals(300L, expireTime);
        verify(redisTemplate, times(1)).getExpire(KEY, TimeUnit.SECONDS);
    }

    /**
     * 测试获取过期时间 - 验证码不存在
     */
    @Test
    @DisplayName("获取过期时间-验证码不存在")
    void testGetExpireTimeNotFound() {
        when(redisTemplate.getExpire(KEY, TimeUnit.SECONDS)).thenReturn(-2L);

        Long expireTime = emailService.getExpireTime(EMAIL);

        assertNotNull(expireTime);
        assertEquals(-2L, expireTime); // -2表示键不存在
        verify(redisTemplate, times(1)).getExpire(KEY, TimeUnit.SECONDS);
    }

    /**
     * 测试连续发送验证码
     */
    @Test
    @DisplayName("连续发送验证码")
    void testSendMultipleCodes() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        doNothing().when(valueOperations).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));

        String code1 = emailService.sendVerificationCode(EMAIL);
        String code2 = emailService.sendVerificationCode(EMAIL);

        assertNotNull(code1);
        assertNotNull(code2);
        assertEquals(6, code1.length());
        assertEquals(6, code2.length());
        // 两次生成的验证码可能不同
        verify(valueOperations, times(2)).set(eq(KEY), anyString(), eq(5L), eq(TimeUnit.MINUTES));
    }

    /**
     * 测试验证后再次验证失败
     */
    @Test
    @DisplayName("验证后再次验证失败")
    void testVerifyTwice() {
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String code = "123456";
        when(valueOperations.get(KEY)).thenReturn(code).thenReturn(null);
        when(redisTemplate.delete(KEY)).thenReturn(true);

        boolean result1 = emailService.verifyCode(EMAIL, code);
        boolean result2 = emailService.verifyCode(EMAIL, code);

        assertTrue(result1);
        assertFalse(result2); // 第二次验证应该失败,因为验证码已被删除
        verify(valueOperations, times(2)).get(KEY);
        verify(redisTemplate, times(1)).delete(KEY);
    }
}
