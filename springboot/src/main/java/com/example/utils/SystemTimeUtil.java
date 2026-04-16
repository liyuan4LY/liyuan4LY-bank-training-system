package com.example.utils;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 系统时间工具类
 * System Time Utility
 * 
 * 功能说明：
 * 1. 统一提供当前时间读取能力
 * 2. 系统时间配置功能已移除，固定使用服务器真实时间
 * 3. 用于请假、考勤等时间相关功能
 */
@Component
public class SystemTimeUtil {

    /**
     * 获取系统当前时间
     * 
     * @return 当前时间
     */
    public LocalDateTime now() {
        return LocalDateTime.now();
    }

    /**
     * 获取当前日期（yyyy-MM-dd格式）
     * 
     * @return 当前日期字符串
     */
    public String today() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        return now().format(formatter);
    }

    /**
     * 获取当前时间（yyyy-MM-dd HH:mm:ss格式）
     * 
     * @return 当前时间字符串
     */
    public String currentTime() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return now().format(formatter);
    }

    /**
     * 获取当前年份
     * 
     * @return 当前年份
     */
    public int currentYear() {
        return now().getYear();
    }

    /**
     * 获取当前月份
     * 
     * @return 当前月份
     */
    public int currentMonth() {
        return now().getMonthValue();
    }

    /**
     * 检查是否为自定义时间模式
     * 
     * @return true-自定义模式，false-真实时间模式
     */
    public boolean isCustomTimeMode() {
        return false;
    }
}
