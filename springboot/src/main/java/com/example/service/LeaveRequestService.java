package com.example.service;

import com.example.entity.LeaveRequest;
import com.example.exception.CustomException;
import com.example.mapper.LeaveRequestMapper;
import com.example.utils.SystemTimeUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 请假申请Service
 * Leave Request Service
 * 
 * 功能说明：
 * 1. 请假申请管理（提交、撤回、修改）
 * 2. 请假审批（通过/拒绝）
 * 3. 请假记录查询
 * 4. 请假统计（年度统计、待审批数量）
 */
@Service
public class LeaveRequestService {

    @Resource
    private LeaveRequestMapper leaveRequestMapper;
    
    @Resource
    private SystemTimeUtil systemTimeUtil;
    
    @Autowired(required = false)
    private NotificationService notificationService;

    // ==================== 请假申请 ====================

    /**
     * 提交请假申请
     * @param leaveRequest 请假申请对象
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer submitLeaveRequest(LeaveRequest leaveRequest) {
        // 参数验证
        if (leaveRequest == null) {
            throw new CustomException("请假申请信息不能为空");
        }
        if (leaveRequest.getEmployeeId() == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (leaveRequest.getLeaveType() == null || leaveRequest.getLeaveType().trim().isEmpty()) {
            throw new CustomException("请假类型不能为空");
        }
        // 验证请假类型必须是合法枚举值
        String leaveType = leaveRequest.getLeaveType().trim().toUpperCase();
        if (!leaveType.equals("SICK") && !leaveType.equals("PERSONAL")
                && !leaveType.equals("ANNUAL") && !leaveType.equals("OTHER")) {
            throw new CustomException("请假类型不合法，只能是 SICK/PERSONAL/ANNUAL/OTHER");
        }
        leaveRequest.setLeaveType(leaveType);
        if (leaveRequest.getStartDate() == null || leaveRequest.getStartDate().trim().isEmpty()) {
            throw new CustomException("开始日期不能为空");
        }
        if (leaveRequest.getEndDate() == null || leaveRequest.getEndDate().trim().isEmpty()) {
            throw new CustomException("结束日期不能为空");
        }
        if (leaveRequest.getReason() == null || leaveRequest.getReason().trim().isEmpty()) {
            throw new CustomException("请假原因不能为空");
        }

        // 验证日期
        LocalDate startDate;
        LocalDate endDate;
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            startDate = LocalDate.parse(leaveRequest.getStartDate(), formatter);
            endDate = LocalDate.parse(leaveRequest.getEndDate(), formatter);
        } catch (Exception e) {
            throw new CustomException("日期格式错误，应为yyyy-MM-dd");
        }

        // 获取当前日期
        LocalDate today = systemTimeUtil.now().toLocalDate();
        
        // 检查不能申请过去的日期
        if (startDate.isBefore(today)) {
            throw new CustomException("不能申请过去的日期");
        }

        // 检查日期逻辑
        if (endDate.isBefore(startDate)) {
            throw new CustomException("结束日期不能早于开始日期");
        }

        // 检查是否有冲突的请假申请
        int conflictCount = leaveRequestMapper.checkConflict(
            leaveRequest.getEmployeeId(),
            leaveRequest.getStartDate(),
            leaveRequest.getEndDate()
        );
        if (conflictCount > 0) {
            throw new CustomException("该时间段已有请假申请，请重新选择");
        }

        // 计算请假天数
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        leaveRequest.setDays(new BigDecimal(days));

        // 设置默认状态
        leaveRequest.setStatus("PENDING");

        // 插入数据库
        int result = leaveRequestMapper.insert(leaveRequest);
        if (result <= 0) {
            throw new CustomException("提交请假申请失败");
        }
        
        // 发送通知给管理员
        if (notificationService != null) {
            try {
                notificationService.sendNotification(createNotification(
                    "新的请假申请",
                    leaveRequest.getEmployeeName() + "提交了请假申请，请及时审批",
                    "ADMIN",
                    null,
                    leaveRequest.getEmployeeId()
                ));
            } catch (Exception e) {
                // 通知发送失败不影响主流程
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
        return leaveRequest.getId();
    }

    /**
     * 撤回请假申请（仅PENDING状态可撤回）
     * @param leaveRequestId 请假申请ID
     * @param employeeId 员工ID（用于验证权限）
     */
    @Transactional(rollbackFor = Exception.class)
    public void withdrawLeaveRequest(Integer leaveRequestId, Integer employeeId) {
        // 参数验证
        if (leaveRequestId == null) {
            throw new CustomException("请假申请ID不能为空");
        }
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }

        // 查询请假申请
        LeaveRequest leaveRequest = leaveRequestMapper.selectById(leaveRequestId);
        if (leaveRequest == null) {
            throw new CustomException("请假申请不存在");
        }

        // 验证是否为本人申请
        if (!leaveRequest.getEmployeeId().equals(employeeId)) {
            throw new CustomException("只能撤回自己的请假申请");
        }

        // 验证状态
        if (!"PENDING".equals(leaveRequest.getStatus())) {
            throw new CustomException("只能撤回待审批的请假申请");
        }

        // 删除请假申请
        int result = leaveRequestMapper.deleteById(leaveRequestId);
        if (result <= 0) {
            throw new CustomException("撤回请假申请失败");
        }
    }

    /**
     * 修改请假申请（仅PENDING状态可修改）
     * @param leaveRequest 请假申请对象
     * @param employeeId 员工ID（用于验证权限）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateLeaveRequest(LeaveRequest leaveRequest, Integer employeeId) {
        // 参数验证
        if (leaveRequest == null || leaveRequest.getId() == null) {
            throw new CustomException("请假申请ID不能为空");
        }
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }

        // 查询请假申请
        LeaveRequest existing = leaveRequestMapper.selectById(leaveRequest.getId());
        if (existing == null) {
            throw new CustomException("请假申请不存在");
        }

        // 验证是否为本人申请
        if (!existing.getEmployeeId().equals(employeeId)) {
            throw new CustomException("只能修改自己的请假申请");
        }

        // 验证状态
        if (!"PENDING".equals(existing.getStatus())) {
            throw new CustomException("只能修改待审批的请假申请");
        }

        // 验证日期（仅在传入了日期字段时才校验）
        if (leaveRequest.getStartDate() != null || leaveRequest.getEndDate() != null) {
            LocalDate startDate;
            LocalDate endDate;
            // 未传的一端用 existing 补足，保证能做完整校验
            String rawStart = leaveRequest.getStartDate() != null
                    ? leaveRequest.getStartDate() : existing.getStartDate();
            String rawEnd = leaveRequest.getEndDate() != null
                    ? leaveRequest.getEndDate() : existing.getEndDate();
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                startDate = LocalDate.parse(rawStart, formatter);
                endDate = LocalDate.parse(rawEnd, formatter);
            } catch (Exception e) {
                throw new CustomException("日期格式错误，应为yyyy-MM-dd");
            }
            if (endDate.isBefore(startDate)) {
                throw new CustomException("结束日期不能早于开始日期");
            }
            // 重新计算天数
            long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
            leaveRequest.setDays(new BigDecimal(days));
        }

        // 补全不可由请求体修改的字段，防止 updateById 把它们更新为 null
        leaveRequest.setEmployeeId(existing.getEmployeeId());
        // 未传入的可选字段也从 existing 中保留，避免覆盖为 null
        if (leaveRequest.getLeaveType() == null) {
            leaveRequest.setLeaveType(existing.getLeaveType());
        }
        if (leaveRequest.getStartDate() == null) {
            leaveRequest.setStartDate(existing.getStartDate());
        }
        if (leaveRequest.getEndDate() == null) {
            leaveRequest.setEndDate(existing.getEndDate());
        }
        if (leaveRequest.getReason() == null) {
            leaveRequest.setReason(existing.getReason());
        }
        if (leaveRequest.getDays() == null) {
            leaveRequest.setDays(existing.getDays());
        }

        // 更新数据库
        int result = leaveRequestMapper.updateById(leaveRequest);
        if (result <= 0) {
            throw new CustomException("修改请假申请失败");
        }
    }

    // ==================== 请假审批 ====================

    /**
     * 审批请假申请（通过）
     * @param leaveRequestId 请假申请ID
     * @param approverId 审批人ID
     * @param comment 审批意见
     */
    @Transactional(rollbackFor = Exception.class)
    public void approveLeaveRequest(Integer leaveRequestId, Integer approverId, String comment) {
        // 参数验证
        if (leaveRequestId == null) {
            throw new CustomException("请假申请ID不能为空");
        }
        if (approverId == null) {
            throw new CustomException("审批人ID不能为空");
        }

        // 查询请假申请
        LeaveRequest leaveRequest = leaveRequestMapper.selectById(leaveRequestId);
        if (leaveRequest == null) {
            throw new CustomException("请假申请不存在");
        }

        // 验证状态
        if (!"PENDING".equals(leaveRequest.getStatus())) {
            throw new CustomException("该请假申请已审批，无法重复操作");
        }

        // 设置审批信息
        leaveRequest.setStatus("APPROVED");
        leaveRequest.setApproverId(approverId);
        leaveRequest.setApproveComment(comment);

        // 更新数据库
        int result = leaveRequestMapper.approve(leaveRequest);
        if (result <= 0) {
            throw new CustomException("审批失败");
        }
        
        // 发送通知给员工
        if (notificationService != null && leaveRequest.getEmployeeId() != null) {
            try {
                String content = "您的请假申请已批准";
                if (comment != null && !comment.trim().isEmpty()) {
                    content += "。审批意见：" + comment;
                }
                notificationService.sendToUser(
                    "请假申请已批准",
                    content,
                    leaveRequest.getEmployeeId(),
                    "EMPLOYEE",
                    approverId
                );
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    /**
     * 拒绝请假申请
     * @param leaveRequestId 请假申请ID
     * @param approverId 审批人ID
     * @param comment 拒绝原因
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectLeaveRequest(Integer leaveRequestId, Integer approverId, String comment) {
        // 参数验证
        if (leaveRequestId == null) {
            throw new CustomException("请假申请ID不能为空");
        }
        if (approverId == null) {
            throw new CustomException("审批人ID不能为空");
        }
        if (comment == null || comment.trim().isEmpty()) {
            throw new CustomException("拒绝原因不能为空");
        }

        // 查询请假申请
        LeaveRequest leaveRequest = leaveRequestMapper.selectById(leaveRequestId);
        if (leaveRequest == null) {
            throw new CustomException("请假申请不存在");
        }

        // 验证状态
        if (!"PENDING".equals(leaveRequest.getStatus())) {
            throw new CustomException("该请假申请已审批，无法重复操作");
        }

        // 设置审批信息
        leaveRequest.setStatus("REJECTED");
        leaveRequest.setApproverId(approverId);
        leaveRequest.setApproveComment(comment);

        // 更新数据库
        int result = leaveRequestMapper.approve(leaveRequest);
        if (result <= 0) {
            throw new CustomException("拒绝失败");
        }
        
        // 发送通知给员工
        if (notificationService != null && leaveRequest.getEmployeeId() != null) {
            try {
                notificationService.sendToUser(
                    "请假申请已拒绝",
                    "您的请假申请已被拒绝。拒绝原因：" + comment,
                    leaveRequest.getEmployeeId(),
                    "EMPLOYEE",
                    approverId
                );
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    // ==================== 查询功能 ====================

    /**
     * 根据ID查询请假申请
     * @param leaveRequestId 请假申请ID
     * @return 请假申请对象
     */
    public LeaveRequest getLeaveRequestById(Integer leaveRequestId) {
        if (leaveRequestId == null) {
            throw new CustomException("请假申请ID不能为空");
        }

        LeaveRequest leaveRequest = leaveRequestMapper.selectById(leaveRequestId);
        if (leaveRequest == null) {
            throw new CustomException("请假申请不存在");
        }

        return leaveRequest;
    }

    /**
     * 查询员工的所有请假记录
     * @param employeeId 员工ID
     * @return 请假记录列表
     */
    public List<LeaveRequest> getEmployeeLeaveRequests(Integer employeeId) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        return leaveRequestMapper.selectByEmployeeId(employeeId);
    }

    /**
     * 查询待审批的请假申请
     * @return 待审批列表
     */
    public List<LeaveRequest> getPendingLeaveRequests() {
        return leaveRequestMapper.selectPendingRequests();
    }

    /**
     * 根据状态查询请假申请
     * @param status 状态（PENDING/APPROVED/REJECTED）
     * @return 请假申请列表
     */
    public List<LeaveRequest> getLeaveRequestsByStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            throw new CustomException("状态不能为空");
        }
        return leaveRequestMapper.selectByStatus(status);
    }

    // ==================== 统计功能 ====================

    /**
     * 统计员工年度请假天数
     * @param employeeId 员工ID
     * @param year 年份
     * @return 请假天数
     */
    public double getEmployeeYearlyLeaveDays(Integer employeeId, Integer year) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (year == null) {
            year = LocalDate.now().getYear();
        }

        Double days = leaveRequestMapper.sumDaysByEmployeeIdAndYear(employeeId, year);
        return days != null ? days : 0.0;
    }

    /**
     * 统计待审批的请假申请数量
     * @return 待审批数量
     */
    public int countPendingRequests() {
        return leaveRequestMapper.countPending();
    }

    /**
     * 查询员工某时间段内的请假记录
     * @param employeeId 员工ID
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 请假记录列表
     */
    public List<LeaveRequest> getLeaveRequestsByDateRange(Integer employeeId, 
                                                          String startDate, 
                                                          String endDate) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (startDate == null || endDate == null) {
            throw new CustomException("日期范围不能为空");
        }

        return leaveRequestMapper.selectByEmployeeIdAndDateRange(employeeId, startDate, endDate);
    }

    /**
     * 统计员工请假情况
     * @param employeeId 员工ID
     * @param year 年份
     * @return 统计信息
     */
    public Map<String, Object> getEmployeeLeaveStats(Integer employeeId, Integer year) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (year == null) {
            year = LocalDate.now().getYear();
        }

        // 统计年度请假天数
        double totalDays = getEmployeeYearlyLeaveDays(employeeId, year);

        // 统计待审批数量
        List<LeaveRequest> pendingRequests = leaveRequestMapper.selectPendingByEmployeeId(employeeId);

        // 统计已批准数量
        List<LeaveRequest> approvedRequests = leaveRequestMapper.selectApprovedByEmployeeId(employeeId);

        Map<String, Object> stats = new HashMap<>();
        stats.put("employeeId", employeeId);
        stats.put("year", year);
        stats.put("totalLeaveDays", totalDays);
        stats.put("pendingCount", pendingRequests.size());
        stats.put("approvedCount", approvedRequests.size());

        return stats;
    }
    
    // ==================== 新增方法 ====================

    /**
     * 分页查询所有请假申请（管理员）
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param status 状态筛选（可为空）
     * @return 分页结果
     */
    /**
     * 分页查询我的请假申请（员工）
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param employeeId 员工ID
     * @param status 状态筛选（可为空）
     * @return 分页结果
     */
    public com.github.pagehelper.PageInfo<LeaveRequest> selectMyPage(Integer pageNum, Integer pageSize,
                                                                      Integer employeeId, String status,
                                                                      String sortBy, String sortOrder) {
        String orderBy = com.example.utils.SortHelper.buildOrderBy(
                sortBy, sortOrder,
                com.example.utils.SortHelper.LEAVE_REQUEST_SORT_FIELDS,
                null);
        if (orderBy != null && !orderBy.isEmpty()) {
            com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        } else {
            com.github.pagehelper.PageHelper.startPage(pageNum, pageSize);
        }
        LeaveRequest condition = new LeaveRequest();
        condition.setEmployeeId(employeeId);
        if (status != null && !status.trim().isEmpty()) {
            condition.setStatus(status);
        }
        List<LeaveRequest> list = leaveRequestMapper.selectAll(condition);
        return com.github.pagehelper.PageInfo.of(list);
    }

    public com.github.pagehelper.PageInfo<LeaveRequest> selectPage(Integer pageNum, Integer pageSize, String status,
                                                                     String employeeName, String username,
                                                                     String sortBy, String sortOrder) {
        // CASE 排序已在 XML selectAll 的 ORDER BY 中实现，此处仅在有用户指定排序时才传 orderBy
        String orderBy = com.example.utils.SortHelper.buildOrderBy(
                sortBy, sortOrder,
                com.example.utils.SortHelper.LEAVE_REQUEST_SORT_FIELDS,
                null);
        if (orderBy != null && !orderBy.isEmpty()) {
            com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        } else {
            com.github.pagehelper.PageHelper.startPage(pageNum, pageSize);
        }
        LeaveRequest condition = new LeaveRequest();
        if (status != null && !status.trim().isEmpty()) {
            condition.setStatus(status);
        }
        if (employeeName != null && !employeeName.trim().isEmpty()) {
            condition.setEmployeeName(employeeName);
        }
        if (username != null && !username.trim().isEmpty()) {
            condition.setUsername(username);
        }
        List<LeaveRequest> list = leaveRequestMapper.selectAll(condition);
        return com.github.pagehelper.PageInfo.of(list);
    }

    /**
     * 年度统计（按类型分组）
     * @param year 年份
     * @return 统计结果
     */
    public Map<String, Object> getYearlyStats(Integer year) {
        if (year == null) {
            year = LocalDate.now().getYear();
        }
        Map<String, Object> stats = leaveRequestMapper.getYearlyStats(year);
        stats.put("year", year);
        return stats;
    }

    /**
     * 按类型统计（某员工某年）
     * @param employeeId 员工ID
     * @param year 年份
     * @return 统计结果列表
     */
    public List<Map<String, Object>> getStatsByType(Integer employeeId, Integer year) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (year == null) {
            year = LocalDate.now().getYear();
        }
        List<Map<String, Object>> rows = leaveRequestMapper.getStatsByType(employeeId, year);

        // 补全缺失的请假类型，确保前端图表始终有完整的4种类型
        java.util.Set<String> existingTypes = new java.util.HashSet<>();
        for (Map<String, Object> row : rows) {
            existingTypes.add((String) row.get("leaveType"));
        }
        for (String type : new String[]{"SICK", "PERSONAL", "ANNUAL", "OTHER"}) {
            if (!existingTypes.contains(type)) {
                Map<String, Object> empty = new HashMap<>();
                empty.put("leaveType", type);
                empty.put("count", 0);
                empty.put("totalDays", 0.0);
                rows.add(empty);
            }
        }
        return rows;
    }
    
    // ==================== 辅助方法 ====================
    
    /**
     * 创建通知对象
     */
    private com.example.entity.Notification createNotification(
            String title, String content, String targetType, 
            Integer targetId, Integer senderId) {
        com.example.entity.Notification notification = new com.example.entity.Notification();
        notification.setTitle(title);
        notification.setContent(content);
        notification.setTargetType(targetType);
        notification.setTargetId(targetId);
        notification.setSenderId(senderId);
        notification.setType("LEAVE");
        notification.setPriority("NORMAL");
        return notification;
    }
}
