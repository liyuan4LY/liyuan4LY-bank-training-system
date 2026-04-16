package com.example.mapper;

import com.example.entity.DatabaseBackupConfig;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 数据库备份配置Mapper
 */
@Mapper
public interface DatabaseBackupConfigMapper {

    @Select("SELECT id, enabled AS enabled, interval_days AS intervalDays, " +
            "last_backup_time AS lastBackupTime, create_time AS createTime, update_time AS updateTime " +
            "FROM database_backup_config ORDER BY id ASC LIMIT 1")
    DatabaseBackupConfig selectCurrent();

    @Insert("INSERT INTO database_backup_config (enabled, interval_days, last_backup_time) " +
            "VALUES (#{enabled}, #{intervalDays}, #{lastBackupTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DatabaseBackupConfig config);

    @Update("UPDATE database_backup_config SET enabled = #{enabled}, interval_days = #{intervalDays} WHERE id = #{id}")
    int updateSettings(DatabaseBackupConfig config);

    @Update("UPDATE database_backup_config SET last_backup_time = #{lastBackupTime} WHERE id = #{id}")
    int updateLastBackupTime(@Param("id") Integer id, @Param("lastBackupTime") LocalDateTime lastBackupTime);
}