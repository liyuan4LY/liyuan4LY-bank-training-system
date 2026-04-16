package com.example.controller;

import com.example.dto.DatabaseBackupSettingsRequest;
import com.example.service.DatabaseBackupConfigService;
import com.example.task.DatabaseBackupTask;
import com.example.utils.Result;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 数据库备份Controller
 * Database Backup Controller
 *
 * 功能：
 * 1. 查询备份状态
 * 2. 更新备份配置
 * 3. 手动触发数据库备份
 */
@Validated
@RestController
@RequestMapping("/api/database-backup")
public class DatabaseBackupController {

     @Autowired
     private DatabaseBackupConfigService databaseBackupConfigService;

    @Autowired(required = false)
    private DatabaseBackupTask databaseBackupTask;

    /**
     * 手动触发数据库备份
     * POST /api/database-backup/manual
     * 权限: SUPER_ADMIN
     *
     * @return 备份结果
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping("/manual")
    public Result<String> manualBackup() {
        if (databaseBackupTask == null) {
            return Result.error("数据库备份服务未配置");
        }

        boolean success = databaseBackupTask.manualBackup();

        if (success) {
            return Result.success("数据库备份成功");
        } else {
            return Result.error("数据库备份失败,请查看日志");
        }
    }

    /**
     * 获取备份状态
     * GET /api/database-backup/status
     * 权限: SUPER_ADMIN
     *
     * @return 备份状态信息
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/status")
    public Result<Map<String, Object>> getBackupStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("enabled", databaseBackupConfigService.isBackupEnabled());
        status.put("intervalDays", databaseBackupConfigService.getBackupIntervalDays());
        status.put("lastBackupTime", databaseBackupConfigService.getLastBackupTime());

        return Result.success(status);
    }

    /**
     * 更新备份配置
     * PUT /api/database-backup/settings
     * 权限: SUPER_ADMIN
     *
     * @param request 配置请求
     * @return 更新结果
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/settings")
    public Result<String> updateBackupSettings(@RequestBody DatabaseBackupSettingsRequest request) {
        if (request == null) {
            return Result.error("请求参数不能为空");
        }

        databaseBackupConfigService.updateSettings(request.getEnabled(), request.getIntervalDays());
        return Result.success("备份配置更新成功");
    }
}
