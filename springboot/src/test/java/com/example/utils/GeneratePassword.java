package com.example.utils;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GeneratePassword {

    @Test
    public void generatePasswordHash() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        
        // 生成admin的密码哈希
        String adminPassword = encoder.encode("admin");
        System.out.println("admin的BCrypt哈希: " + adminPassword);
        System.out.println("验证: " + encoder.matches("admin", adminPassword));
        
        // 生成123456的密码哈希
        String employeePassword = encoder.encode("123456");
        System.out.println("\n123456的BCrypt哈希: " + employeePassword);
        System.out.println("验证: " + encoder.matches("123456", employeePassword));
    }
}
