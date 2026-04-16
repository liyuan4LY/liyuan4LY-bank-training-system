package com.example.entity;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 数据库备份配置实体类
 */
@Data
public class DatabaseBackupConfig {

    private Integer id;
    private Boolean enabled;
    private Integer intervalDays;
    private LocalDateTime lastBackupTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}