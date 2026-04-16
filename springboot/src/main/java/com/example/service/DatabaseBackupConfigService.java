package com.example.service;

import com.example.entity.DatabaseBackupConfig;
import com.example.exception.CustomException;
import com.example.mapper.DatabaseBackupConfigMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 数据库备份配置服务
 */
@Service
public class DatabaseBackupConfigService {

    private static final int DEFAULT_INTERVAL_DAYS = 7;
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private DatabaseBackupConfigMapper databaseBackupConfigMapper;

    public DatabaseBackupConfig getCurrentConfig() {
        DatabaseBackupConfig config = databaseBackupConfigMapper.selectCurrent();
        if (config != null) {
            return config;
        }

        DatabaseBackupConfig defaultConfig = new DatabaseBackupConfig();
        defaultConfig.setEnabled(Boolean.TRUE);
        defaultConfig.setIntervalDays(DEFAULT_INTERVAL_DAYS);
        defaultConfig.setLastBackupTime(null);
        databaseBackupConfigMapper.insert(defaultConfig);

        if (defaultConfig.getId() != null) {
            return defaultConfig;
        }

        config = databaseBackupConfigMapper.selectCurrent();
        if (config != null) {
            return config;
        }

        throw new CustomException("初始化数据库备份配置失败");
    }

    public boolean isBackupEnabled() {
        return Boolean.TRUE.equals(getCurrentConfig().getEnabled());
    }

    public int getBackupIntervalDays() {
        Integer intervalDays = getCurrentConfig().getIntervalDays();
        if (intervalDays == null || intervalDays < 1) {
            return DEFAULT_INTERVAL_DAYS;
        }
        return intervalDays;
    }

    public String getLastBackupTime() {
        LocalDateTime lastBackupTime = getCurrentConfig().getLastBackupTime();
        if (lastBackupTime == null) {
            return null;
        }
        return lastBackupTime.format(DATETIME_FORMATTER);
    }

    @Transactional
    public void updateSettings(Boolean enabled, Integer intervalDays) {
        if (enabled == null) {
            throw new CustomException("自动备份开关不能为空");
        }
        if (intervalDays != null && intervalDays < 1) {
            throw new CustomException("备份间隔至少为1天");
        }
        if (Boolean.TRUE.equals(enabled) && intervalDays == null) {
            throw new CustomException("启用自动备份时必须提供合法的备份间隔天数");
        }

        DatabaseBackupConfig config = getCurrentConfig();
        config.setEnabled(enabled);
        if (intervalDays != null) {
            config.setIntervalDays(intervalDays);
        }

        databaseBackupConfigMapper.updateSettings(config);
    }

    @Transactional
    public void updateLastBackupTime(LocalDateTime lastBackupTime) {
        if (lastBackupTime == null) {
            throw new CustomException("备份时间不能为空");
        }

        DatabaseBackupConfig config = getCurrentConfig();
        databaseBackupConfigMapper.updateLastBackupTime(config.getId(), lastBackupTime);
    }
}