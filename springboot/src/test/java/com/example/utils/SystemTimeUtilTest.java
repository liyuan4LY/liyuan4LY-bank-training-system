package com.example.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SystemTimeUtil 单元测试
 */
@DisplayName("系统时间工具类测试")
class SystemTimeUtilTest {

    private final SystemTimeUtil systemTimeUtil = new SystemTimeUtil();

    // ==================== now() 测试 ====================

    @Test
    @DisplayName("获取当前时间 - 返回服务器真实时间")
    void now_ReturnsCurrentTime() {
        // Act
        LocalDateTime result = systemTimeUtil.now();

        // Assert
        assertNotNull(result);
        assertTrue(result.isAfter(LocalDateTime.now().minusMinutes(1)));
        assertTrue(result.isBefore(LocalDateTime.now().plusMinutes(1)));
    }

    // ==================== today() 测试 ====================

    @Test
    @DisplayName("获取当前日期 - 返回yyyy-MM-dd格式")
    void today_ReturnsFormattedDate() {
        // Act
        String result = systemTimeUtil.today();

        // Assert
        assertNotNull(result);
        assertEquals(10, result.length());
    }

    // ==================== currentTime() 测试 ====================

    @Test
    @DisplayName("获取当前时间字符串 - 返回yyyy-MM-dd HH:mm:ss格式")
    void currentTime_ReturnsFormattedDateTime() {
        // Act
        String result = systemTimeUtil.currentTime();

        // Assert
        assertNotNull(result);
        assertEquals(19, result.length());
    }

    // ==================== currentYear() 测试 ====================

    @Test
    @DisplayName("获取当前年份 - 成功")
    void currentYear_ReturnsYear() {
        // Act
        int result = systemTimeUtil.currentYear();

        // Assert
        assertTrue(result >= 2024);
    }

    // ==================== currentMonth() 测试 ====================

    @Test
    @DisplayName("获取当前月份 - 成功")
    void currentMonth_ReturnsMonth() {
        // Act
        int result = systemTimeUtil.currentMonth();

        // Assert
        assertTrue(result >= 1 && result <= 12);
    }

    // ==================== isCustomTimeMode() 测试 ====================

    @Test
    @DisplayName("检查是否为自定义时间模式 - 固定返回false")
    void isCustomTimeMode_ReturnsFalse() {
        assertFalse(systemTimeUtil.isCustomTimeMode());
    }
}
