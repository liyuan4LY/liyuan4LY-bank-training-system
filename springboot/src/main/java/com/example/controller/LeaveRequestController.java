package com.example.controller;

import com.example.entity.LeaveRequest;
import com.example.service.LeaveRequestService;
import com.example.utils.Result;
import com.github.pagehelper.PageInfo;
import com.example.entity.SecurityUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 请假申请Controller
 * Leave Request Controller
 *
 * 功能：
 * 1. 请假申请管理(提交、撤回、修改)
 * 2. 请假审批(通过、拒绝)
 * 3. 请假记录查询
 * 4. 请假统计
 */
@Validated
@RestController
@RequestMapping("/api/leave-request")
public class LeaveRequestController {

    @Resource
    private LeaveRequestService leaveRequestService;

    // ==================== 员工操作 ====================

    /**
     * 提交请假申请
     * POST /api/leave-request/submit
     * 权限: EMPLOYEE
     *
     * @param leaveRequest 请假信息(包含employeeId、leaveType、startDate、endDate、reason等)
     * @return 成功信息
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @PostMapping("/submit")
    public Result<Map<String, Object>> submitLeaveRequest(@RequestBody LeaveRequest leaveRequest) {
        // 从 JWT 读取当前登录员工的 ID 和姓名，覆盖请求体中的值，防止越权伪造
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        leaveRequest.setEmployeeId(currentUser.getUserId());
        leaveRequest.setEmployeeName(currentUser.getName());
        Integer newId = leaveRequestService.submitLeaveRequest(leaveRequest);
        Map<String, Object> data = new HashMap<>();
        data.put("id", newId);
        return Result.success(data);
    }

    /**
     * 撤回请假申请(仅PENDING状态可撤回)
     * DELETE /api/leave-request/withdraw/{id}
     * 权限: EMPLOYEE
     *
     * @param id 请假申请ID
     * @return 成功信息
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @DeleteMapping("/withdraw/{id}")
    public Result<String> withdrawLeaveRequest(@PathVariable Integer id) {
        // 从 JWT 读取当前登录员工的 ID，不信任请求体传来的 employeeId
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        leaveRequestService.withdrawLeaveRequest(id, currentUser.getUserId());
        return Result.success("请假申请已撤回");
    }

    /**
     * 修改请假申请(仅PENDING状态可修改)
     * PUT /api/leave-request/update
     * 权限: EMPLOYEE
     *
     * @param leaveRequest 请假信息
     * @return 成功信息
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @PutMapping("/update")
    public Result<String> updateLeaveRequest(@RequestBody LeaveRequest leaveRequest) {
        // 从 JWT 读取当前登录员工的 ID，覆盖请求体中的 employeeId
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        leaveRequestService.updateLeaveRequest(leaveRequest, currentUser.getUserId());
        return Result.success("请假申请已更新");
    }

    /**
     * 查询我的请假记录
     * GET /api/leave-request/my-list
     * 权限: EMPLOYEE
     *
     * @return 请假记录列表
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @GetMapping("/my-list")
    public Result<List<LeaveRequest>> getMyLeaveRequests() {
        // 从 JWT 读取当前登录员工的 ID，无需外部传参
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        List<LeaveRequest> list = leaveRequestService.getEmployeeLeaveRequests(currentUser.getUserId());
        return Result.success(list);
    }

    /**
     * 分页查询我的请假记录
     * GET /api/leave-request/my-page
     * 权限: EMPLOYEE
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @GetMapping("/my-page")
    public Result<PageInfo<LeaveRequest>> selectMyPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        PageInfo<LeaveRequest> pageInfo = leaveRequestService.selectMyPage(pageNum, pageSize, currentUser.getUserId(), status, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    // ==================== 管理员操作 ====================

    /**
     * 分页查询所有请假申请
     * GET /api/leave-request/page
     * 权限: ADMIN
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param status 状态(可选)
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/page")
    public Result<PageInfo<LeaveRequest>> selectPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String employeeName,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        PageInfo<LeaveRequest> pageInfo = leaveRequestService.selectPage(pageNum, pageSize, status, employeeName, username, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 根据ID查询请假详情
     * GET /api/leave-request/{id}
     * 权限: ALL
     *
     * @param id 请假申请ID
     * @return 请假详情
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/{id}")
    public Result<LeaveRequest> selectById(@PathVariable Integer id) {
        LeaveRequest leaveRequest = leaveRequestService.getLeaveRequestById(id);
        return Result.success(leaveRequest);
    }

    /**
     * 批准请假申请
     * PUT /api/leave-request/approve/{id}
     * 权限: ADMIN
     *
     * @param id 请假申请ID
     * @param params 包含approveComment(可选)
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/approve/{id}")
    public Result<String> approveLeaveRequest(@PathVariable Integer id, @RequestBody Map<String, Object> params) {
        // 从 JWT 读取当前审批人身份，不信任请求体中的 approverId/approverName
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String approveComment = (String) params.get("approveComment");

        leaveRequestService.approveLeaveRequest(id, currentUser.getUserId(), approveComment);
        return Result.success("请假已批准");
    }

    /**
     * 拒绝请假申请
     * PUT /api/leave-request/reject/{id}
     * 权限: ADMIN
     *
     * @param id 请假申请ID
     * @param params 包含approveComment(必填)
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/reject/{id}")
    public Result<String> rejectLeaveRequest(@PathVariable Integer id, @RequestBody Map<String, Object> params) {
        // 从 JWT 读取当前审批人身份，不信任请求体中的 approverId/approverName
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String approveComment = (String) params.get("approveComment");

        if (approveComment == null || approveComment.trim().isEmpty()) {
            return Result.error("拒绝原因不能为空");
        }

        leaveRequestService.rejectLeaveRequest(id, currentUser.getUserId(), approveComment);
        return Result.success("请假已拒绝");
    }

    // ==================== 统计功能 ====================

    /**
     * 统计待审批的请假数量
     * GET /api/leave-request/pending-count
     * 权限: ADMIN
     *
     * @return 待审批数量
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/pending-count")
    public Result<Integer> countPendingRequests() {
        int count = leaveRequestService.countPendingRequests();
        return Result.success(count);
    }

    /**
     * 统计某员工的年度请假天数
     * GET /api/leave-request/yearly-stats
     * 权限: ADMIN
     *
     * @param year 年份(可选,默认当前年份)
     * @return 请假天数统计
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/yearly-stats")
    public Result<Map<String, Object>> getYearlyStats(@RequestParam(required = false) Integer year) {
        Map<String, Object> stats = leaveRequestService.getYearlyStats(year);
        return Result.success(stats);
    }

    /**
     * 按类型统计请假(某员工某年)
     * GET /api/leave-request/stats-by-type
     * 权限: ADMIN/EMPLOYEE
     *
     * @param employeeId 员工ID
     * @param year 年份(可选)
     * @return 各类型请假统计
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/stats-by-type")
    public Result<List<Map<String, Object>>> getStatsByType(
            @RequestParam Integer employeeId,
            @RequestParam(required = false) Integer year) {
        List<Map<String, Object>> stats = leaveRequestService.getStatsByType(employeeId, year);
        return Result.success(stats);
    }
}
