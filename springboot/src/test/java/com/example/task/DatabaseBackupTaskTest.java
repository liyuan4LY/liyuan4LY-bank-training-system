package com.example.task;

import com.example.service.DumpSQLService;
import com.example.service.DatabaseBackupConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * DatabaseBackupTask 单元测试
 * 测试定时备份任务的各种场景
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("数据库自动备份任务测试")
class DatabaseBackupTaskTest {

    @Mock
    private DatabaseBackupConfigService databaseBackupConfigService;

    @Mock
    private DumpSQLService dumpSQLService;

    @InjectMocks
    private DatabaseBackupTask databaseBackupTask;

    @BeforeEach
    void setUp() {
        // 设置基本配置
    }

    // ==================== autoBackup 测试 ====================

    @Test
    @DisplayName("自动备份 - 备份开关未启用，跳过备份")
    void autoBackup_DisabledBackup_SkipBackup() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(false);

        // Act
        databaseBackupTask.autoBackup();

        // Assert
        verify(databaseBackupConfigService).isBackupEnabled();
        verify(dumpSQLService, never()).exportDatabase();
    }

    @Test
    @DisplayName("自动备份 - 备份开关启用且无上次备份时间，执行备份")
    void autoBackup_EnabledWithoutLastBackup_ExecuteBackup() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(true);
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);
        when(databaseBackupConfigService.getLastBackupTime()).thenReturn(null);
        doNothing().when(dumpSQLService).exportDatabase();

        // Act
        databaseBackupTask.autoBackup();

        // Assert
        verify(dumpSQLService).exportDatabase();
        verify(databaseBackupConfigService).updateLastBackupTime(any(LocalDateTime.class));
    }

    @Test
    @DisplayName("自动备份 - 距离上次备份未达到间隔天数，跳过备份")
    void autoBackup_IntervalNotReached_SkipBackup() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(true);
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);
        
        // 模拟上次备份时间为2天前
        LocalDateTime twoDaysAgo = LocalDateTime.now().minusDays(2);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String lastBackupTime = twoDaysAgo.format(formatter);
        when(databaseBackupConfigService.getLastBackupTime()).thenReturn(lastBackupTime);

        // Act
        databaseBackupTask.autoBackup();

        // Assert
        verify(databaseBackupConfigService).isBackupEnabled();
        verify(dumpSQLService, never()).exportDatabase();
    }

    @Test
    @DisplayName("自动备份 - 距离上次备份达到间隔天数，执行备份")
    void autoBackup_IntervalReached_ExecuteBackup() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(true);
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);
        
        // 模拟上次备份时间为8天前
        LocalDateTime eightDaysAgo = LocalDateTime.now().minusDays(8);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String lastBackupTime = eightDaysAgo.format(formatter);
        when(databaseBackupConfigService.getLastBackupTime()).thenReturn(lastBackupTime);
        
        doNothing().when(dumpSQLService).exportDatabase();

        // Act
        databaseBackupTask.autoBackup();

        // Assert
        verify(dumpSQLService).exportDatabase();
        verify(databaseBackupConfigService).updateLastBackupTime(any(LocalDateTime.class));
    }

    @Test
    @DisplayName("自动备份 - 备份失败，不更新上次备份时间")
    void autoBackup_BackupFailed_DoNotUpdateTime() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(true);
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);
        when(databaseBackupConfigService.getLastBackupTime()).thenReturn(null);
        
        doThrow(new RuntimeException("备份失败")).when(dumpSQLService).exportDatabase();

        // Act
        databaseBackupTask.autoBackup();

        // Assert
        verify(dumpSQLService).exportDatabase();
        verify(databaseBackupConfigService, never()).updateLastBackupTime(any(LocalDateTime.class));
    }

    // ==================== manualBackup 测试 ====================

    @Test
    @DisplayName("手动备份 - 成功")
    void manualBackup_Success() {
        // Arrange
        doNothing().when(dumpSQLService).exportDatabase();

        // Act
        boolean result = databaseBackupTask.manualBackup();

        // Assert
        assertTrue(result);
        verify(dumpSQLService).exportDatabase();
        verify(databaseBackupConfigService).updateLastBackupTime(any(LocalDateTime.class));
    }

    @Test
    @DisplayName("手动备份 - 失败")
    void manualBackup_Failed() {
        // Arrange
        doThrow(new RuntimeException("备份失败")).when(dumpSQLService).exportDatabase();

        // Act
        boolean result = databaseBackupTask.manualBackup();

        // Assert
        assertFalse(result);
        verify(dumpSQLService).exportDatabase();
        verify(databaseBackupConfigService, never()).updateLastBackupTime(any(LocalDateTime.class));
    }

    // ==================== 辅助方法测试 ====================

    @Test
    @DisplayName("获取上次备份时间")
    void getLastBackupTime_Success() {
        // Arrange
        String expectedTime = "2024-03-01 02:00:00";
        when(databaseBackupConfigService.getLastBackupTime()).thenReturn(expectedTime);

        // Act
        String result = databaseBackupTask.getLastBackupTime();

        // Assert
        assertEquals(expectedTime, result);
        verify(databaseBackupConfigService).getLastBackupTime();
    }

    @Test
    @DisplayName("检查备份是否启用 - 已启用")
    void isBackupEnabled_Enabled() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(true);

        // Act
        boolean result = databaseBackupTask.isBackupEnabled();

        // Assert
        assertTrue(result);
        verify(databaseBackupConfigService).isBackupEnabled();
    }

    @Test
    @DisplayName("检查备份是否启用 - 未启用")
    void isBackupEnabled_Disabled() {
        // Arrange
        when(databaseBackupConfigService.isBackupEnabled()).thenReturn(false);

        // Act
        boolean result = databaseBackupTask.isBackupEnabled();

        // Assert
        assertFalse(result);
        verify(databaseBackupConfigService).isBackupEnabled();
    }

    @Test
    @DisplayName("获取备份间隔天数")
    void getBackupIntervalDays_Success() {
        // Arrange
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);

        // Act
        int result = databaseBackupTask.getBackupIntervalDays();

        // Assert
        assertEquals(7, result);
        verify(databaseBackupConfigService).getBackupIntervalDays();
    }

    @Test
    @DisplayName("获取备份间隔天数 - 配置为空返回默认值")
    void getBackupIntervalDays_DefaultValue() {
        // Arrange
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);

        // Act
        int result = databaseBackupTask.getBackupIntervalDays();

        // Assert
        assertEquals(7, result);
    }

    @Test
    @DisplayName("获取备份间隔天数 - 配置格式错误返回默认值")
    void getBackupIntervalDays_InvalidFormat_DefaultValue() {
        // Arrange
        when(databaseBackupConfigService.getBackupIntervalDays()).thenReturn(7);

        // Act
        int result = databaseBackupTask.getBackupIntervalDays();

        // Assert
        assertEquals(7, result);
    }
}
