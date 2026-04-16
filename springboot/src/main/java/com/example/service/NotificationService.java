package com.example.service;

import com.example.entity.Admin;
import com.example.entity.Employee;
import com.example.entity.Notification;
import com.example.entity.SecurityUser;
import com.example.exception.CustomException;
import com.example.mapper.AdminMapper;
import com.example.mapper.EmployeeMapper;
import com.example.mapper.NotificationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 通知Service（重构版）
 *
 * 新架构：
 * - notification 存储通知本体
 * - notification_read 为每个目标用户存储一条收件记录（发送时创建，is_read 控制已读状态）
 * - 用户删除 = 删除 notification_read 记录（通知本体不变）
 * - 管理员管理面板删除 = 删除 notification 记录（CASCADE 自动删除 notification_read）
 */
@Service
public class NotificationService {

    @Resource
    private NotificationMapper notificationMapper;
    @Resource
    private EmployeeMapper employeeMapper;
    @Resource
    private AdminMapper adminMapper;

    // ==================== 通知发送 ====================

    /**
     * 发送通知（核心方法）：插入 notification + 为所有目标用户创建 notification_read 记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer sendNotification(Notification notification) {
        if (notification == null) {
            throw new CustomException("通知信息不能为空");
        }
        if (notification.getTitle() == null || notification.getTitle().trim().isEmpty()) {
            throw new CustomException("通知标题不能为空");
        }
        if (notification.getContent() == null || notification.getContent().trim().isEmpty()) {
            throw new CustomException("通知内容不能为空");
        }
        if (notification.getTargetType() == null || notification.getTargetType().trim().isEmpty()) {
            throw new CustomException("目标类型不能为空");
        }
        java.util.Set<String> validTargetTypes = java.util.Set.of("ALL", "EMPLOYEE", "ADMIN", "PERSONAL");
        if (!validTargetTypes.contains(notification.getTargetType())) {
            throw new CustomException("目标类型不正确，仅允许：ALL/EMPLOYEE/ADMIN/PERSONAL");
        }
        if ("PERSONAL".equals(notification.getTargetType()) && notification.getTargetId() == null) {
            throw new CustomException("PERSONAL类型通知必须指定targetId");
        }
        if ("PERSONAL".equals(notification.getTargetType()) && notification.getTargetRole() == null) {
            throw new CustomException("PERSONAL类型通知必须指定targetRole（EMPLOYEE/ADMIN）");
        }
        if (notification.getType() == null || notification.getType().trim().isEmpty()) {
            notification.setType("SYSTEM");
        }
        java.util.Set<String> validTypes = java.util.Set.of("SYSTEM", "COURSE", "LEAVE", "ABSENCE", "OTHER");
        if (!validTypes.contains(notification.getType())) {
            throw new CustomException("通知类型不正确，仅允许：SYSTEM/COURSE/LEAVE/ABSENCE/OTHER");
        }
        if (notification.getPriority() == null || notification.getPriority().trim().isEmpty()) {
            notification.setPriority("NORMAL");
        }
        java.util.Set<String> validPriorities = java.util.Set.of("HIGH", "NORMAL", "LOW");
        if (!validPriorities.contains(notification.getPriority())) {
            throw new CustomException("优先级不正确，仅允许：HIGH/NORMAL/LOW");
        }

        // 1. 插入 notification 本体
        int result = notificationMapper.insert(notification);
        if (result <= 0) {
            throw new CustomException("发送通知失败");
        }
        Integer notificationId = notification.getId();

        // 2. 为目标用户创建 notification_read 记录
        createReadRecords(notificationId, notification.getTargetType(),
                notification.getTargetId(), notification.getTargetRole());

        return notificationId;
    }

    /**
     * 根据通知目标类型，为所有目标用户插入 notification_read 记录
     */
    private void createReadRecords(Integer notificationId, String targetType,
                                    Integer targetId, String targetRole) {
        switch (targetType) {
            case "PERSONAL":
                notificationMapper.insertReadRecord(notificationId, targetId, targetRole);
                break;
            case "EMPLOYEE": {
                List<Employee> employees = employeeMapper.selectActiveEmployees();
                List<Integer> ids = employees.stream().map(Employee::getId).collect(Collectors.toList());
                if (!ids.isEmpty()) {
                    notificationMapper.batchInsertReadRecords(notificationId, ids, "EMPLOYEE");
                }
                break;
            }
            case "ADMIN": {
                List<Admin> admins = adminMapper.selectAllAdmins(null, null, "ACTIVE", null);
                List<Integer> ids = admins.stream().map(Admin::getId).collect(Collectors.toList());
                if (!ids.isEmpty()) {
                    notificationMapper.batchInsertReadRecords(notificationId, ids, "ADMIN");
                }
                break;
            }
            case "ALL": {
                List<Employee> employees = employeeMapper.selectActiveEmployees();
                List<Integer> empIds = employees.stream().map(Employee::getId).collect(Collectors.toList());
                if (!empIds.isEmpty()) {
                    notificationMapper.batchInsertReadRecords(notificationId, empIds, "EMPLOYEE");
                }
                List<Admin> admins = adminMapper.selectAllAdmins(null, null, "ACTIVE", null);
                List<Integer> adminIds = admins.stream().map(Admin::getId).collect(Collectors.toList());
                if (!adminIds.isEmpty()) {
                    notificationMapper.batchInsertReadRecords(notificationId, adminIds, "ADMIN");
                }
                break;
            }
            default:
                break;
        }
    }

    /**
     * 发送给所有人的通知
     */
    @Transactional(rollbackFor = Exception.class)
    public void sendToAll(String title, String content, Integer senderId) {
        Notification notification = new Notification();
        notification.setTitle(title);
        notification.setContent(content);
        notification.setSenderId(senderId);
        notification.setTargetType("ALL");
        notification.setType("SYSTEM");
        notification.setPriority("HIGH");
        sendNotification(notification);
    }

    /**
     * 发送给指定用户的个人通知
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void sendToUser(String title, String content, Integer targetId, String targetRole,
                           Integer senderId) {
        Notification notification = new Notification();
        notification.setTitle(title);
        notification.setContent(content);
        notification.setTargetId(targetId);
        notification.setTargetRole(targetRole);
        notification.setSenderId(senderId);
        notification.setTargetType("PERSONAL");
        sendNotification(notification);
    }

    /**
     * 发送给指定角色的所有用户
     */
    @Transactional(rollbackFor = Exception.class)
    public void sendToRole(String title, String content, String role, Integer senderId) {
        if (role == null || role.trim().isEmpty()) {
            throw new CustomException("角色不能为空");
        }
        java.util.Set<String> validRoles = java.util.Set.of("ALL", "EMPLOYEE", "ADMIN");
        if (!validRoles.contains(role)) {
            throw new CustomException("角色类型不正确，仅允许：ALL/EMPLOYEE/ADMIN");
        }
        Notification notification = new Notification();
        notification.setTitle(title);
        notification.setContent(content);
        notification.setSenderId(senderId);
        notification.setTargetType(role);
        notification.setType("SYSTEM");
        notification.setPriority("NORMAL");

        // 用 sendToRole 插入 notification（不设 targetId/targetRole）
        int result = notificationMapper.sendToRole(notification);
        if (result <= 0) {
            throw new CustomException("发送通知失败");
        }
        // 创建 notification_read 记录
        createReadRecords(notification.getId(), role, null, null);
    }

    // ==================== 已读/未读管理 ====================

    /**
     * 标记单条通知为已读（UPDATE notification_read SET is_read = 1）
     */
    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(Integer notificationId, SecurityUser currentUser) {
        if (notificationId == null) {
            throw new CustomException("通知ID不能为空");
        }
        notificationMapper.markAsRead(notificationId, currentUser.getUserId(), currentUser.getRole());
    }

    /**
     * 批量标记为已读
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchMarkAsRead(List<Integer> ids, SecurityUser currentUser) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        notificationMapper.batchMarkAsRead(ids, currentUser.getUserId(), currentUser.getRole());
    }

    /**
     * 标记用户所有通知为已读
     */
    @Transactional(rollbackFor = Exception.class)
    public void markAllAsRead(Integer userId, String role) {
        if (userId == null) {
            throw new CustomException("用户ID不能为空");
        }
        if (role == null || role.trim().isEmpty()) {
            role = "EMPLOYEE";
        }
        notificationMapper.markAllAsRead(userId, role);
    }

    // ==================== 用户删除（删除 notification_read 记录） ====================

    /**
     * 用户批量删除通知（删除自己的 notification_read 记录，通知本体不变）
     */
    @Transactional(rollbackFor = Exception.class)
    public void userBatchDelete(List<Integer> ids, SecurityUser currentUser) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        notificationMapper.batchDeleteUserReadRecords(ids, currentUser.getUserId(), currentUser.getRole());
    }

    // ==================== 管理员管理面板删除（删除 notification 本体，CASCADE 删除 notification_read） ====================

    /**
     * 管理员从管理面板删除通知（删除 notification 本体，CASCADE 级联清理 notification_read）
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminBatchDeleteNotifications(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (Integer id : ids) {
            notificationMapper.deleteById(id);
        }
    }

    // ==================== 查询功能 ====================

    /**
     * 根据ID查询通知详情
     */
    public Notification getNotificationById(Integer notificationId, SecurityUser currentUser) {
        if (notificationId == null) {
            throw new CustomException("通知ID不能为空");
        }
        Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null) {
            throw new CustomException("通知不存在");
        }
        return notification;
    }

    /**
     * 分页查询用户通知（基于 notification_read），支持 isRead/type 筛选
     */
    public com.github.pagehelper.PageInfo<Notification> selectPageByUser(Integer userId, String role,
                                                                          Integer pageNum, Integer pageSize,
                                                                          Integer isRead, String type,
                                                                          String sortBy, String sortOrder) {
        if (userId == null) {
            throw new CustomException("用户ID不能为空");
        }
        if (role == null || role.trim().isEmpty()) {
            role = "EMPLOYEE";
        }
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.NOTIFICATION_SORT_FIELDS, "create_time DESC");
        com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        List<Notification> list = notificationMapper.selectPageByUser(userId, role, isRead, type);
        return com.github.pagehelper.PageInfo.of(list);
    }

    /**
     * 管理员"我的通知"分页查询（基于 notification_read，等同于 selectPageByUser）
     */
    public com.github.pagehelper.PageInfo<Notification> selectPage(Integer pageNum, Integer pageSize,
                                                                    Notification filter,
                                                                    SecurityUser currentUser,
                                                                    String sortBy, String sortOrder) {
        if (filter == null) {
            filter = new Notification();
        }
        Integer currentAdminId = currentUser != null ? currentUser.getUserId() : null;
        Integer isSuper = (currentUser != null && currentUser.getIsSuper() != null)
                ? currentUser.getIsSuper() : 0;
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.NOTIFICATION_SORT_FIELDS, "create_time DESC");
        com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        List<Notification> list = notificationMapper.selectAllForAdmin(filter, currentAdminId, isSuper);
        return com.github.pagehelper.PageInfo.of(list);
    }

    /**
     * 管理员通知管理面板：分页查询所有管理员发送的通知
     */
    public com.github.pagehelper.PageInfo<Notification> selectAdminSentPage(Integer pageNum, Integer pageSize,
                                                                             Notification filter,
                                                                             String sortBy, String sortOrder) {
        if (filter == null) {
            filter = new Notification();
        }
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.NOTIFICATION_SORT_FIELDS, "create_time DESC");
        com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        List<Notification> list = notificationMapper.selectAdminSentNotifications(filter);
        return com.github.pagehelper.PageInfo.of(list);
    }

    /**
     * 查询用户的未读通知列表
     */
    public List<Notification> getUnreadNotifications(Integer userId, String role) {
        if (userId == null) {
            throw new CustomException("用户ID不能为空");
        }
        if (role == null || role.trim().isEmpty()) {
            role = "EMPLOYEE";
        }
        return notificationMapper.selectUnreadByUserId(userId, role);
    }

    /**
     * 查询用户最新N条通知
     */
    public List<Notification> getLatestNotifications(Integer userId, String role, Integer limit) {
        if (userId == null) {
            throw new CustomException("用户ID不能为空");
        }
        if (role == null || role.trim().isEmpty()) {
            role = "EMPLOYEE";
        }
        if (limit == null || limit <= 0) {
            limit = 5;
        }
        return notificationMapper.selectLatestByUserId(userId, role, limit);
    }

    // ==================== 统计功能 ====================

    /**
     * 统计用户未读通知数量
     */
    public int countUnread(Integer userId, String role) {
        if (userId == null) {
            return 0;
        }
        if (role == null || role.trim().isEmpty()) {
            role = "EMPLOYEE";
        }
        return notificationMapper.countUnreadForUser(userId, role);
    }

    public Integer getUnreadCount(Integer userId, String role) {
        return countUnread(userId, role);
    }

    public int countAll() {
        return notificationMapper.countAll();
    }

    public int countByType(String type) {
        if (type == null || type.trim().isEmpty()) {
            throw new CustomException("通知类型不能为空");
        }
        return notificationMapper.countByType(type);
    }

    // ==================== 清理功能 ====================

    /**
     * 清理旧通知（超过指定天数，CASCADE 自动清理 notification_read）
     */
    @Transactional(rollbackFor = Exception.class)
    public int clearOldNotifications(Integer days) {
        if (days == null || days <= 0) {
            days = 30;
        }
        return notificationMapper.deleteOldNotifications(days);
    }

    /**
     * 获取通知统计（按类型分组）
     */
    public List<java.util.Map<String, Object>> getNotificationStats() {
        return notificationMapper.getNotificationStats();
    }

    public List<Notification> selectByDateRange(String startDate, String endDate) {
        if (startDate == null || endDate == null) {
            throw new CustomException("日期范围不能为空");
        }
        return notificationMapper.selectByDateRange(startDate, endDate);
    }
}
