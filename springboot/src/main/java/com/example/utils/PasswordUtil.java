package com.example.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 密码工具类
 * 使用Spring Security的BCryptPasswordEncoder进行密码加密
 * BCrypt是一种自适应哈希函数,比MD5更安全
 */
@Component
public class PasswordUtil {

    private static PasswordEncoder passwordEncoder;

    /**
     * 注入PasswordEncoder(通过setter注入,解决static问题)
     */
    @Autowired
    public void setPasswordEncoder(PasswordEncoder encoder) {
        PasswordUtil.passwordEncoder = encoder;
    }

    /**
     * 加密密码
     * @param rawPassword 原始密码
     * @return 加密后的密码(BCrypt格式,每次加密结果不同)
     */
    public static String encode(String rawPassword) {
        if (passwordEncoder == null) {
            throw new IllegalStateException("PasswordEncoder未初始化,请确保Spring Security已启用");
        }
        return passwordEncoder.encode(rawPassword);
    }

    /**
     * 验证密码
     * @param rawPassword 原始密码(用户输入)
     * @param encodedPassword 加密后的密码(数据库存储)
     * @return 是否匹配
     */
    public static boolean matches(String rawPassword, String encodedPassword) {
        if (passwordEncoder == null) {
            throw new IllegalStateException("PasswordEncoder未初始化,请确保Spring Security已启用");
        }
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }
}
