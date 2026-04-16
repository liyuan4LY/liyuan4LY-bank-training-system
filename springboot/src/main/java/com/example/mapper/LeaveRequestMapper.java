package com.example.mapper;

import com.example.entity.LeaveRequest;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 请假申请数据访问接口
 * 对应数据库表：leave_request
 */
@Mapper
public interface LeaveRequestMapper {

    /**
     * 根据ID查询请假申请（关联员工姓名）
     */
    @Select("SELECT lr.*, e.name AS employee_name, a.name AS approver_name FROM leave_request lr " +
            "LEFT JOIN employee e ON lr.employee_id = e.id " +
            "LEFT JOIN admin a ON lr.approver_id = a.id WHERE lr.id = #{id}")
    LeaveRequest selectById(Integer id);

    /**
     * 新增请假申请
     */
    @Insert("INSERT INTO leave_request (employee_id, leave_type, start_date, end_date, " +
            "days, reason, status) " +
            "VALUES (#{employeeId}, #{leaveType}, #{startDate}, #{endDate}, " +
            "#{days}, #{reason}, 'PENDING')")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(LeaveRequest leaveRequest);

    /**
     * 删除请假申请
     */
    @Delete("DELETE FROM leave_request WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 更新请假申请
     */
    @Update("UPDATE leave_request SET " +
            "leave_type = #{leaveType}, start_date = #{startDate}, end_date = #{endDate}, " +
            "days = #{days}, reason = #{reason} WHERE id = #{id} AND status = 'PENDING'")
    int updateById(LeaveRequest leaveRequest);

    /**
     * 审批请假申请（通过/拒绝）
     */
    @Update("UPDATE leave_request SET status = #{status}, approver_id = #{approverId}, " +
            "approve_time = NOW(), approve_comment = #{approveComment} " +
            "WHERE id = #{id}")
    int approve(LeaveRequest leaveRequest);

    /**
     * 查询所有请假申请（支持多条件查询）
     * 复杂查询，使用XML实现
     */
    List<LeaveRequest> selectAll(LeaveRequest leaveRequest);

    /**
     * 根据员工ID查询请假记录
     */
    @Select("SELECT lr.*, e.name AS employee_name, a.name AS approver_name FROM leave_request lr " +
            "LEFT JOIN employee e ON lr.employee_id = e.id " +
            "LEFT JOIN admin a ON lr.approver_id = a.id " +
            "WHERE lr.employee_id = #{employeeId} ORDER BY lr.create_time DESC")
    List<LeaveRequest> selectByEmployeeId(Integer employeeId);

    /**
     * 根据状态查询请假申请
     */
    @Select("SELECT * FROM leave_request WHERE status = #{status} ORDER BY create_time DESC")
    List<LeaveRequest> selectByStatus(String status);

    /**
     * 查询待审批的请假申请
     */
    @Select("SELECT * FROM leave_request WHERE status = 'PENDING' ORDER BY create_time ASC")
    List<LeaveRequest> selectPendingRequests();

    /**
     * 查询某员工待审批的请假申请
     */
    @Select("SELECT * FROM leave_request WHERE employee_id = #{employeeId} AND status = 'PENDING' " +
            "ORDER BY create_time DESC")
    List<LeaveRequest> selectPendingByEmployeeId(Integer employeeId);

    /**
     * 查询某员工已批准的请假记录
     */
    @Select("SELECT * FROM leave_request WHERE employee_id = #{employeeId} AND status = 'APPROVED' " +
            "ORDER BY start_date DESC")
    List<LeaveRequest> selectApprovedByEmployeeId(Integer employeeId);

    /**
     * 统计某员工的请假总天数（某年）
     */
    @Select("SELECT IFNULL(SUM(days), 0) FROM leave_request " +
            "WHERE employee_id = #{employeeId} AND status = 'APPROVED' " +
            "AND YEAR(start_date) = #{year}")
    Double sumDaysByEmployeeIdAndYear(@Param("employeeId") Integer employeeId, @Param("year") Integer year);

    /**
     * 统计待审批的请假申请数量
     */
    @Select("SELECT COUNT(*) FROM leave_request WHERE status = 'PENDING'")
    int countPending();

    /**
     * 查询某时间段内的请假记录
     */
    @Select("SELECT * FROM leave_request WHERE employee_id = #{employeeId} " +
            "AND status = 'APPROVED' " +
            "AND ((start_date <= #{endDate} AND end_date >= #{startDate})) " +
            "ORDER BY start_date")
    List<LeaveRequest> selectByEmployeeIdAndDateRange(@Param("employeeId") Integer employeeId,
                                                       @Param("startDate") String startDate,
                                                       @Param("endDate") String endDate);

    /**
     * 检查某员工在指定时间段是否有请假记录
     */
    @Select("SELECT COUNT(*) FROM leave_request " +
            "WHERE employee_id = #{employeeId} AND status IN ('PENDING', 'APPROVED') " +
            "AND ((start_date <= #{endDate} AND end_date >= #{startDate}))")
    int checkConflict(@Param("employeeId") Integer employeeId,
                      @Param("startDate") String startDate,
                      @Param("endDate") String endDate);

    // ==================== 新增方法（根据底层代码修改清单添加） ====================

    /**
     * 年度汇总统计（总数/通过/拒绝/待审/已批准天数）
     * @param year 年份
     * @return Map包含：totalRequests, approvedCount, rejectedCount, pendingCount, totalDays
     */
    @Select("SELECT " +
            "COUNT(*) AS totalRequests, " +
            "SUM(CASE WHEN status='APPROVED' THEN 1 ELSE 0 END) AS approvedCount, " +
            "SUM(CASE WHEN status='REJECTED' THEN 1 ELSE 0 END) AS rejectedCount, " +
            "SUM(CASE WHEN status='PENDING' THEN 1 ELSE 0 END) AS pendingCount, " +
            "IFNULL(SUM(CASE WHEN status='APPROVED' THEN days ELSE 0 END), 0) AS totalDays " +
            "FROM leave_request " +
            "WHERE YEAR(start_date) = #{year}")
    java.util.Map<String, Object> getYearlyStats(@Param("year") Integer year);

    /**
     * 按类型统计（某员工某年的请假情况）
     * @param employeeId 员工ID
     * @param year 年份
     * @return 统计列表
     */
    @Select("SELECT leave_type AS leaveType, " +
            "COUNT(*) AS count, " +
            "IFNULL(SUM(days), 0) AS totalDays " +
            "FROM leave_request " +
            "WHERE employee_id = #{employeeId} " +
            "AND YEAR(start_date) = #{year} " +
            "AND status = 'APPROVED' " +
            "GROUP BY leave_type")
    List<java.util.Map<String, Object>> getStatsByType(@Param("employeeId") Integer employeeId,
                                                        @Param("year") Integer year);
}
