package com.example.utils;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordTest {

    @Test
    public void testPasswordMatch() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        
        String rawPassword = "admin";
        String hashedPassword = "$2a$10$Qg8xFqK8XhW4rYqW9kfgM.IvJj4HvKhbD6YhQv4/6YqD9fPHzV6Nm";
        
        boolean matches = encoder.matches(rawPassword, hashedPassword);
        
        System.out.println("原始密码: " + rawPassword);
        System.out.println("哈希密码: " + hashedPassword);
        System.out.println("是否匹配: " + matches);
        
        if (matches) {
            System.out.println("✅ 密码验证成功!");
        } else {
            System.out.println("❌ 密码验证失败!");
        }
    }
}
