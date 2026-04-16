package com.example.mapper;

import com.example.entity.AbsenceRecord;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 缺勤记录数据访问接口
 * 对应数据库表：absence_record
 */
@Mapper
public interface AbsenceRecordMapper {

    /**
     * 根据ID查询缺勤记录（关联员工姓名）
     */
    @Select("SELECT ar.*, e.name AS employee_name FROM absence_record ar " +
            "LEFT JOIN employee e ON ar.employee_id = e.id WHERE ar.id = #{id}")
    AbsenceRecord selectById(Integer id);

    /**
     * 新增缺勤记录
     */
    @Insert("INSERT INTO absence_record (employee_id, absence_date, absence_type, reason, remark) " +
            "VALUES (#{employeeId}, #{absenceDate}, #{absenceType}, #{reason}, #{remark})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AbsenceRecord absenceRecord);

    /**
     * 删除缺勤记录
     */
    @Delete("DELETE FROM absence_record WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 更新缺勤记录
     */
    @Update("UPDATE absence_record SET employee_id = #{employeeId}, " +
            "absence_date = #{absenceDate}, absence_type = #{absenceType}, reason = #{reason}, " +
            "remark = #{remark} WHERE id = #{id}")
    int updateById(AbsenceRecord absenceRecord);

    /**
     * 查询所有缺勤记录（支持多条件查询）
     * 复杂查询，使用XML实现
     */
    List<AbsenceRecord> selectAll(AbsenceRecord absenceRecord);

    /**
     * 根据员工ID查询缺勤记录
     */
    @Select("SELECT ar.*, e.name AS employee_name FROM absence_record ar " +
            "LEFT JOIN employee e ON ar.employee_id = e.id " +
            "WHERE ar.employee_id = #{employeeId} ORDER BY ar.absence_date DESC")
    List<AbsenceRecord> selectByEmployeeId(Integer employeeId);

    /**
     * 根据缺勤类型查询
     */
    @Select("SELECT * FROM absence_record WHERE absence_type = #{absenceType} ORDER BY absence_date DESC")
    List<AbsenceRecord> selectByAbsenceType(String absenceType);

    /**
     * 查询某员工某月的缺勤记录
     */
    @Select("SELECT * FROM absence_record WHERE employee_id = #{employeeId} " +
            "AND DATE_FORMAT(absence_date, '%Y-%m') = #{yearMonth} " +
            "ORDER BY absence_date DESC")
    List<AbsenceRecord> selectByEmployeeIdAndMonth(@Param("employeeId") Integer employeeId,
                                                     @Param("yearMonth") String yearMonth);

    /**
     * 查询某时间段内的缺勤记录
     */
    @Select("SELECT * FROM absence_record WHERE employee_id = #{employeeId} " +
            "AND absence_date >= #{startDate} AND absence_date <= #{endDate} " +
            "ORDER BY absence_date DESC")
    List<AbsenceRecord> selectByEmployeeIdAndDateRange(@Param("employeeId") Integer employeeId,
                                                         @Param("startDate") String startDate,
                                                         @Param("endDate") String endDate);

    /**
     * 统计某员工的缺勤次数
     */
    @Select("SELECT COUNT(*) FROM absence_record WHERE employee_id = #{employeeId}")
    int countByEmployeeId(Integer employeeId);

    /**
     * 统计某员工某年的缺勤次数
     */
    @Select("SELECT COUNT(*) FROM absence_record WHERE employee_id = #{employeeId} " +
            "AND YEAR(absence_date) = #{year}")
    int countByEmployeeIdAndYear(@Param("employeeId") Integer employeeId, @Param("year") Integer year);

    /**
     * 统计某员工某类型的缺勤次数
     */
    @Select("SELECT COUNT(*) FROM absence_record WHERE employee_id = #{employeeId} " +
            "AND absence_type = #{absenceType}")
    int countByEmployeeIdAndType(@Param("employeeId") Integer employeeId,
                                  @Param("absenceType") String absenceType);

    /**
     * 查询最近的缺勤记录
     */
    @Select("SELECT * FROM absence_record ORDER BY create_time DESC LIMIT #{limit}")
    List<AbsenceRecord> selectRecentRecords(Integer limit);

    /**
     * 查询某日期的所有缺勤记录
     */
    @Select("SELECT * FROM absence_record WHERE absence_date = #{absenceDate} ORDER BY create_time DESC")
    List<AbsenceRecord> selectByDate(String absenceDate);

    /**
     * 检查某员工某日期是否已有相同类型的缺勤记录
     * 唯一性约束为 (employee_id, absence_date, absence_type)
     * 同一天允许有不同类型（如 LATE + EARLY），但不允许同类型重复
     */
    @Select("SELECT COUNT(*) FROM absence_record WHERE employee_id = #{employeeId} " +
            "AND absence_date = #{absenceDate} AND absence_type = #{absenceType}")
    int checkExist(@Param("employeeId") Integer employeeId,
                   @Param("absenceDate") String absenceDate,
                   @Param("absenceType") String absenceType);

    // ==================== 新增统计方法 ====================

    /**
     * 查询某月的缺勤统计（按日期分组，含各类型数量）
     */
    @Select("SELECT absence_date AS absenceDate, " +
            "COUNT(*) AS count, " +
            "SUM(CASE WHEN absence_type = 'LATE'   THEN 1 ELSE 0 END) AS lateCount, " +
            "SUM(CASE WHEN absence_type = 'EARLY'  THEN 1 ELSE 0 END) AS earlyCount, " +
            "SUM(CASE WHEN absence_type = 'ABSENT' THEN 1 ELSE 0 END) AS absentCount, " +
            "SUM(CASE WHEN absence_type = 'OTHER'  THEN 1 ELSE 0 END) AS otherCount " +
            "FROM absence_record " +
            "WHERE DATE_FORMAT(absence_date, '%Y-%m') = #{yearMonth} " +
            "GROUP BY absence_date " +
            "ORDER BY absence_date")
    List<java.util.Map<String, Object>> getMonthlyStats(String yearMonth);

    /**
     * 按缺勤类型统计（某员工某年）
     */
    @Select("SELECT absence_type AS absenceType, COUNT(*) AS count " +
            "FROM absence_record " +
            "WHERE employee_id = #{employeeId} AND YEAR(absence_date) = #{year} " +
            "GROUP BY absence_type")
    List<java.util.Map<String, Object>> getStatsByType(@Param("employeeId") Integer employeeId,
                                                         @Param("year") Integer year);

    /**
     * 查询部门缺勤排名（关联employee表）
     */
    @Select("SELECT e.department, " +
            "COUNT(*) AS count, " +
            "SUM(CASE WHEN ar.absence_type = 'LATE'   THEN 1 ELSE 0 END) AS lateCount, " +
            "SUM(CASE WHEN ar.absence_type = 'EARLY'  THEN 1 ELSE 0 END) AS earlyCount, " +
            "SUM(CASE WHEN ar.absence_type = 'ABSENT' THEN 1 ELSE 0 END) AS absentCount, " +
            "SUM(CASE WHEN ar.absence_type = 'OTHER'  THEN 1 ELSE 0 END) AS otherCount " +
            "FROM absence_record ar " +
            "LEFT JOIN employee e ON ar.employee_id = e.id " +
            "WHERE YEAR(ar.absence_date) = #{year} " +
            "GROUP BY e.department " +
            "ORDER BY count DESC " +
            "LIMIT #{limit}")
    List<java.util.Map<String, Object>> getDepartmentRanking(@Param("year") Integer year,
                                                               @Param("limit") Integer limit);
}
