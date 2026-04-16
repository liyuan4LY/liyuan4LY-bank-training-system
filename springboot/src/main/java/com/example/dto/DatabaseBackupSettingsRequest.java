package com.example.dto;

/**
 * 数据库备份配置更新请求
 */
public class DatabaseBackupSettingsRequest {

    private Boolean enabled;

    private Integer intervalDays;

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public Integer getIntervalDays() {
        return intervalDays;
    }

    public void setIntervalDays(Integer intervalDays) {
        this.intervalDays = intervalDays;
    }
}