package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@MapperScan("com.example.mapper")
@EnableCaching
//开启定时任务支持
@EnableScheduling
public class SpringbootApplication {

    public static void main(String[] args) {
        // 强制 JVM 使用 Asia/Shanghai 时区，避免 VPN/TUN 模式干扰系统时区检测
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        SpringApplication.run(SpringbootApplication.class, args);
    }

}
