package com.example.controller;

import com.example.dto.BatchDeleteRequest;
import com.example.entity.Admin;
import com.example.entity.Employee;
import com.example.entity.Notification;
import com.example.entity.SecurityUser;
import com.example.mapper.AdminMapper;
import com.example.mapper.EmployeeMapper;
import com.example.service.NotificationService;
import com.example.utils.Result;
import com.github.pagehelper.PageInfo;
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
 * 通知Controller
 * Notification Controller
 *
 * 功能：
 * 1. 发送通知(管理员)
 * 2. 查看通知(所有用户)
 * 3. 标记已读/未读
 * 4. 删除通知
 * 5. 未读通知统计
 */
@Validated
@RestController
@RequestMapping("/api/notification")
public class NotificationController {

    @Resource
    private NotificationService notificationService;
    @Resource
    private EmployeeMapper employeeMapper;
    @Resource
    private AdminMapper adminMapper;

    // ==================== 发送通知 ====================

    /**
     * 发送通知
     * POST /api/notification/send
     * 权限: ADMIN
     *
     * senderId 和 senderName 从 JWT Token 中自动读取，不接受客户端传入，防止冒充其他用户发送
     *
     * @param notification 通知信息(包含title、content、targetType、targetId等)
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/send")
    public Result<Map<String, Object>> sendNotification(@RequestBody Map<String, Object> body) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Notification notification = new Notification();
        notification.setTitle((String) body.get("title"));
        notification.setContent((String) body.get("content"));
        notification.setType((String) body.get("type"));
        notification.setPriority((String) body.get("priority"));
        notification.setTargetType((String) body.get("targetType"));
        notification.setSenderId(currentUser.getUserId());

        // PERSONAL 类型：前端传 targetUsername + targetRole，后端查ID
        if ("PERSONAL".equals(notification.getTargetType())) {
            String targetUsername = (String) body.get("targetUsername");
            String targetRole = (String) body.get("targetRole");
            if (targetUsername == null || targetUsername.trim().isEmpty()) {
                return Result.error("请指定目标用户名");
            }
            if (targetRole == null || targetRole.trim().isEmpty()) {
                return Result.error("请指定目标角色");
            }
            notification.setTargetRole(targetRole);
            if ("EMPLOYEE".equals(targetRole)) {
                Employee emp = employeeMapper.selectByUsername(targetUsername.trim());
                if (emp == null) return Result.error("员工 " + targetUsername + " 不存在");
                notification.setTargetId(emp.getId());
            } else if ("ADMIN".equals(targetRole)) {
                Admin admin = adminMapper.selectByUsername(targetUsername.trim());
                if (admin == null) return Result.error("管理员 " + targetUsername + " 不存在");
                notification.setTargetId(admin.getId());
            } else {
                return Result.error("targetRole 仅允许 EMPLOYEE 或 ADMIN");
            }
        }

        Integer newId = notificationService.sendNotification(notification);
        Map<String, Object> data = new HashMap<>();
        data.put("id", newId);
        return Result.success("通知发送成功", data);
    }

    // ==================== 查看通知 ====================

    /**
     * 分页查询我的通知
     * GET /api/notification/my-page
     * 权限: ALL
     *
     * userId 和 role 从 JWT Token 中自动读取，无需传参，防止越权查询他人通知
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param isRead   已读状态筛选（0-未读/1-已读，可选）；过滤时 0=is_read=0，1=is_read>0
     * @param type     通知类型筛选（SYSTEM/COURSE/LEAVE/ABSENCE/OTHER，可选）
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/my-page")
    public Result<PageInfo<Notification>> getMyNotificationsPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) Integer isRead,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        // 从 JWT Token 中提取当前登录用户的 userId 和 role，防止传入他人 userId 进行越权查询
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer userId = currentUser.getUserId();
        String role = currentUser.getRole();
        PageInfo<Notification> pageInfo = notificationService.selectPageByUser(userId, role, pageNum, pageSize, isRead, type, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 管理员"我的通知"分页查询（等同于 my-page，基于 notification_read 过滤当前管理员的通知）
     * GET /api/notification/page
     * 权限: ADMIN
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/page")
    public Result<PageInfo<Notification>> selectPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Integer isRead,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String senderName,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        Notification filter = new Notification();
        filter.setType(type);
        filter.setTargetType(targetType);
        filter.setPriority(priority);
        filter.setIsRead(isRead);
        filter.setTitle(title);
        filter.setSenderName(senderName);
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        PageInfo<Notification> pageInfo = notificationService.selectPage(pageNum, pageSize, filter, currentUser, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 管理员通知管理面板：分页查询所有管理员发送的通知
     * GET /api/notification/admin-sent
     * 权限: ADMIN
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/admin-sent")
    public Result<PageInfo<Notification>> selectAdminSentPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        Notification filter = new Notification();
        filter.setType(type);
        filter.setTargetType(targetType);
        filter.setTitle(title);
        PageInfo<Notification> pageInfo = notificationService.selectAdminSentPage(pageNum, pageSize, filter, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 根据ID查询通知详情
     * GET /api/notification/{id}
     * 权限: ALL（含所有权校验：员工只能查询属于自己的 PERSONAL 通知或全体可见通知）
     *
     * @param id 通知ID
     * @return 通知详情
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/{id}")
    public Result<Notification> selectById(@PathVariable Integer id) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Notification notification = notificationService.getNotificationById(id, currentUser);
        return Result.success(notification);
    }

    // ==================== 标记已读/未读 ====================

    /**
     * 标记通知为已读（is_read 计数+1）
     * PUT /api/notification/mark-read/{id}
     * 权限: ALL
     * 员工对 PERSONAL 类型通知只能操作 targetId = 自己 userId 的；广播类不受限制。管理员小限制。
     *
     * @param id 通知ID
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @PutMapping("/mark-read/{id}")
    public Result<String> markAsRead(@PathVariable Integer id) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        notificationService.markAsRead(id, currentUser);
        return Result.success("已标记为已读");
    }

    /**
     * 批量标记为已读（is_read 计数逐条+1）
     * PUT /api/notification/mark-read-batch
     * 权限: ALL
     * 员工对 PERSONAL 类型通知只能操作 targetId = 自己 userId 的；广播类不受限制。管理员无限制。
     *
     * @param params 包含ids数组
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @PutMapping("/mark-read-batch")
    public Result<String> batchMarkAsRead(@RequestBody BatchDeleteRequest request) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        notificationService.batchMarkAsRead(request.getIds(), currentUser);
        return Result.success("批量标记成功");
    }

    /**
     * 标记所有通知为已读
     * PUT /api/notification/mark-all-read
     * 权限: ALL
     *
     * userId 从JWT Token中自动提取，无需传入任何参数，防止标记他人通知已读
     *
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @PutMapping("/mark-all-read")
    public Result<String> markAllAsRead() {
        // 从JWT Token提取当前登录用户ID和角色，防止跨角色ID冲突以及通过传入他人 userId 越权标记他人通知已读
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer userId = currentUser.getUserId();
        String role = currentUser.getRole();
        notificationService.markAllAsRead(userId, role);
        return Result.success("所有通知已标记为已读");
    }

    // ==================== 删除通知 ====================

    /**
     * 用户删除通知（删除 notification_read 记录，通知本体不受影响）
     * DELETE /api/notification/batch
     * 权限: ALL
     * Body: {"ids": [1]} 单条 / {"ids": [1,2,3]} 批量
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @DeleteMapping("/batch")
    public Result<String> userBatchDelete(@RequestBody BatchDeleteRequest request) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        notificationService.userBatchDelete(request.getIds(), currentUser);
        return Result.success("删除成功");
    }

    /**
     * 管理员管理面板删除通知（删除 notification 记录，CASCADE 自动清理 notification_read）
     * DELETE /api/notification/admin-batch
     * 权限: ADMIN
     * Body: {"ids": [1]} 单条 / {"ids": [1,2,3]} 批量
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @DeleteMapping("/admin-batch")
    public Result<String> adminBatchDelete(@RequestBody BatchDeleteRequest request) {
        notificationService.adminBatchDeleteNotifications(request.getIds());
        return Result.success("删除成功");
    }

    // ==================== 统计功能 ====================

    /**
     * 获取未读通知数量
     * GET /api/notification/unread-count
     * 权限: ALL
     *
     * userId 和 role 从JWT Token中自动提取，无需传参
     *
     * @return 未读数量
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/unread-count")
    public Result<Integer> getUnreadCount() {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer userId = currentUser.getUserId();
        String role = currentUser.getRole();
        int count = notificationService.getUnreadCount(userId, role);
        return Result.success(count);
    }

    /**
     * 获取最新通知
     * GET /api/notification/latest
     * 权限: ALL
     *
     * userId 和 role 从JWT Token中自动提取，无需传参
     *
     * @param limit 返回数量(默认5)
     * @return 最新通知列表
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/latest")
    public Result<List<Notification>> getLatestNotifications(
            @RequestParam(defaultValue = "5") Integer limit) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer userId = currentUser.getUserId();
        String role = currentUser.getRole();
        List<Notification> list = notificationService.getLatestNotifications(userId, role, limit);
        return Result.success(list);
    }
}
