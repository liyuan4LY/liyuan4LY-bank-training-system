package com.example.task;

import com.example.service.DumpSQLService;
import com.example.service.DatabaseBackupConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 数据库自动备份定时任务
 * Database Automatic Backup Task
 * 
 * 功能说明：
 * 1. 定时执行数据库备份（每天凌晨2点）
 * 2. 根据数据库备份配置控制是否执行备份
 * 3. 支持配置备份间隔天数
 * 4. 记录上次备份时间
 */
@Component
public class DatabaseBackupTask {

    private static final Logger log = LoggerFactory.getLogger(DatabaseBackupTask.class);

    @Autowired(required = false)
    private DatabaseBackupConfigService databaseBackupConfigService;

    @Autowired(required = false)
    private DumpSQLService dumpSQLService;

    /**
     * 定时备份任务
     * 每天凌晨2点执行
     * cron表达式：秒 分 时 日 月 周
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void autoBackup() {
        log.info("数据库自动备份任务开始执行...");

        // 检查必要的服务是否注入
        if (databaseBackupConfigService == null || dumpSQLService == null) {
            log.warn("DatabaseBackupConfigService或DumpSQLService未注入，跳过备份");
            return;
        }

        try {
            // 1. 检查备份开关
            if (!databaseBackupConfigService.isBackupEnabled()) {
                log.info("自动备份已禁用，跳过备份");
                return;
            }

            // 2. 检查备份间隔
            int intervalDays = databaseBackupConfigService.getBackupIntervalDays();

            // 3. 检查距离上次备份是否达到间隔天数
            String lastBackupTimeStr = databaseBackupConfigService.getLastBackupTime();
            if (lastBackupTimeStr != null && !lastBackupTimeStr.trim().isEmpty()) {
                try {
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                    LocalDateTime lastBackupTime = LocalDateTime.parse(lastBackupTimeStr, formatter);
                    LocalDateTime now = LocalDateTime.now();
                    
                    long daysSinceLastBackup = java.time.temporal.ChronoUnit.DAYS.between(lastBackupTime, now);
                    
                    if (daysSinceLastBackup < intervalDays) {
                        log.info("距离上次备份仅{}天，未达到备份间隔{}天，跳过备份", daysSinceLastBackup, intervalDays);
                        return;
                    }
                } catch (Exception e) {
                    log.warn("解析上次备份时间失败，将执行备份: {}", e.getMessage());
                }
            }

            // 4. 执行备份
            log.info("开始执行数据库备份...");
            boolean success = executeBackup();

            if (success) {
                // 5. 更新上次备份时间
                LocalDateTime currentTime = LocalDateTime.now();
                databaseBackupConfigService.updateLastBackupTime(currentTime);
                
                log.info("数据库备份成功，备份时间：{}", currentTime);
            } else {
                log.error("数据库备份失败");
            }

        } catch (Exception e) {
            log.error("数据库备份任务执行异常: {}", e.getMessage(), e);
        }

        log.info("数据库自动备份任务执行完毕");
    }

    /**
     * 立即执行备份
     * 可被Controller手动调用
     * 
     * @return 是否备份成功
     */
    public boolean manualBackup() {
        log.info("手动触发数据库备份...");

        if (dumpSQLService == null) {
            log.error("DumpSQLService未注入，无法执行备份");
            return false;
        }

        try {
            boolean success = executeBackup();
            
            if (success && databaseBackupConfigService != null) {
                // 更新上次备份时间
                databaseBackupConfigService.updateLastBackupTime(LocalDateTime.now());
            }
            
            return success;
        } catch (Exception e) {
            log.error("手动备份执行异常: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 执行备份操作
     * 
     * @return 是否成功
     */
    private boolean executeBackup() {
        try {
            // 调用DumpSQLService执行SQL导出
            dumpSQLService.exportDatabase();
            return true;
        } catch (Exception e) {
            log.error("执行备份失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 获取上次备份时间
     * 
     * @return 上次备份时间字符串
     */
    public String getLastBackupTime() {
        if (databaseBackupConfigService == null) {
            return null;
        }
        return databaseBackupConfigService.getLastBackupTime();
    }

    /**
     * 获取备份是否启用
     * 
     * @return true-启用，false-禁用
     */
    public boolean isBackupEnabled() {
        if (databaseBackupConfigService == null) {
            return false;
        }
        return databaseBackupConfigService.isBackupEnabled();
    }

    /**
     * 获取备份间隔天数
     * 
     * @return 间隔天数
     */
    public int getBackupIntervalDays() {
        if (databaseBackupConfigService == null) {
            return 7;
        }
        return databaseBackupConfigService.getBackupIntervalDays();
    }
}
