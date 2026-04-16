package com.example.service;

import com.example.entity.DatabaseBackupConfig;
import com.example.exception.CustomException;
import com.example.mapper.DatabaseBackupConfigMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("数据库备份配置服务测试")
class DatabaseBackupConfigServiceTest {

    @Mock
    private DatabaseBackupConfigMapper databaseBackupConfigMapper;

    @InjectMocks
    private DatabaseBackupConfigService databaseBackupConfigService;

    @Test
    @DisplayName("获取当前配置 - 配置存在")
    void getCurrentConfig_Exists() {
        DatabaseBackupConfig config = new DatabaseBackupConfig();
        config.setId(1);
        config.setEnabled(Boolean.TRUE);
        config.setIntervalDays(7);
        when(databaseBackupConfigMapper.selectCurrent()).thenReturn(config);

        DatabaseBackupConfig result = databaseBackupConfigService.getCurrentConfig();

        assertEquals(1, result.getId());
        assertTrue(result.getEnabled());
        assertEquals(7, result.getIntervalDays());
    }

    @Test
    @DisplayName("获取当前配置 - 配置缺失时自动初始化")
    void getCurrentConfig_InitDefault() {
        DatabaseBackupConfig inserted = new DatabaseBackupConfig();
        inserted.setId(1);
        inserted.setEnabled(Boolean.TRUE);
        inserted.setIntervalDays(7);

        when(databaseBackupConfigMapper.selectCurrent()).thenReturn(null, inserted);

        DatabaseBackupConfig result = databaseBackupConfigService.getCurrentConfig();

        assertEquals(1, result.getId());
        assertTrue(result.getEnabled());
        assertEquals(7, result.getIntervalDays());
        verify(databaseBackupConfigMapper).insert(any(DatabaseBackupConfig.class));
    }

    @Test
    @DisplayName("获取备份间隔 - 配置为空时返回默认值")
    void getBackupIntervalDays_DefaultValue() {
        DatabaseBackupConfig config = new DatabaseBackupConfig();
        config.setId(1);
        config.setEnabled(Boolean.TRUE);
        config.setIntervalDays(null);
        when(databaseBackupConfigMapper.selectCurrent()).thenReturn(config);

        int result = databaseBackupConfigService.getBackupIntervalDays();

        assertEquals(7, result);
    }

    @Test
    @DisplayName("获取上次备份时间 - 未备份时返回空")
    void getLastBackupTime_Empty() {
        DatabaseBackupConfig config = new DatabaseBackupConfig();
        config.setId(1);
        config.setEnabled(Boolean.TRUE);
        config.setIntervalDays(7);
        config.setLastBackupTime(null);
        when(databaseBackupConfigMapper.selectCurrent()).thenReturn(config);

        String result = databaseBackupConfigService.getLastBackupTime();

        assertNull(result);
    }

    @Test
    @DisplayName("更新备份配置 - 启用时必须传间隔")
    void updateSettings_MissingInterval_ThrowsException() {
        CustomException exception = assertThrows(CustomException.class,
                () -> databaseBackupConfigService.updateSettings(Boolean.TRUE, null));

        assertEquals("启用自动备份时必须提供合法的备份间隔天数", exception.getMessage());
        verify(databaseBackupConfigMapper, never()).updateSettings(any(DatabaseBackupConfig.class));
    }

    @Test
    @DisplayName("更新备份配置 - 成功")
    void updateSettings_Success() {
        DatabaseBackupConfig config = new DatabaseBackupConfig();
        config.setId(1);
        config.setEnabled(Boolean.TRUE);
        config.setIntervalDays(7);
        when(databaseBackupConfigMapper.selectCurrent()).thenReturn(config);

        databaseBackupConfigService.updateSettings(Boolean.FALSE, 30);

        assertEquals(Boolean.FALSE, config.getEnabled());
        assertEquals(30, config.getIntervalDays());
        verify(databaseBackupConfigMapper).updateSettings(config);
    }

    @Test
    @DisplayName("更新上次备份时间 - 成功")
    void updateLastBackupTime_Success() {
        DatabaseBackupConfig config = new DatabaseBackupConfig();
        config.setId(1);
        when(databaseBackupConfigMapper.selectCurrent()).thenReturn(config);

        LocalDateTime lastBackupTime = LocalDateTime.of(2026, 3, 11, 9, 30, 0);
        databaseBackupConfigService.updateLastBackupTime(lastBackupTime);

        verify(databaseBackupConfigMapper).updateLastBackupTime(eq(1), eq(lastBackupTime));
    }
}