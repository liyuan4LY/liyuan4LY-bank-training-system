package com.example.mapper;

import com.example.entity.Notification;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 通知数据访问接口
 * 对应数据库表：notification + notification_read
 *
 * 新架构说明：
 * - notification 存储通知本体
 * - notification_read 为每个目标用户存储一条收件记录（发送时创建，is_read 控制已读状态）
 * - 用户删除 = 删除 notification_read 记录（通知本体不变）
 * - 管理员删除 = 删除 notification 记录（CASCADE 自动删除 notification_read）
 */
@Mapper
public interface NotificationMapper {

    // ==================== notification 表基本操作 ====================

    /**
     * 根据ID查询通知（含发送者姓名）
     */
    @Select("SELECT n.*, a.name AS sender_name FROM notification n " +
            "LEFT JOIN admin a ON n.sender_id = a.id WHERE n.id = #{id}")
    Notification selectById(Integer id);

    /**
     * 新增通知
     */
    @Insert("INSERT INTO notification (title, content, type, sender_id, target_type, " +
            "target_id, target_role, priority) " +
            "VALUES (#{title}, #{content}, #{type}, #{senderId}, #{targetType}, " +
            "#{targetId}, #{targetRole}, IFNULL(#{priority}, 'NORMAL'))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Notification notification);

    /**
     * 删除通知（CASCADE 自动清理 notification_read）
     */
    @Delete("DELETE FROM notification WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 更新通知
     */
    @Update("UPDATE notification SET title = #{title}, content = #{content}, type = #{type}, " +
            "priority = #{priority} WHERE id = #{id}")
    int updateById(Notification notification);

    /**
     * 向指定角色发送通知（target_type = 角色名）
     */
    @Insert("INSERT INTO notification (title, content, type, sender_id, target_type, " +
            "target_id, target_role, priority) " +
            "VALUES (#{title}, #{content}, #{type}, #{senderId}, #{targetType}, " +
            "NULL, NULL, IFNULL(#{priority}, 'NORMAL'))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int sendToRole(Notification notification);

    // ==================== notification_read 表操作 ====================

    /**
     * 插入单条收件记录（发送通知时调用）
     */
    @Insert("INSERT IGNORE INTO notification_read (notification_id, user_id, role, is_read) " +
            "VALUES (#{notificationId}, #{userId}, #{role}, 0)")
    int insertReadRecord(@Param("notificationId") Integer notificationId,
                         @Param("userId") Integer userId, @Param("role") String role);

    /**
     * 批量插入收件记录（XML实现，发送广播通知时调用）
     */
    int batchInsertReadRecords(@Param("notificationId") Integer notificationId,
                               @Param("userIds") List<Integer> userIds, @Param("role") String role);

    /**
     * 标记单条通知为已读
     */
    @Update("UPDATE notification_read SET is_read = 1 WHERE notification_id = #{notificationId} " +
            "AND user_id = #{userId} AND role = #{role}")
    int markAsRead(@Param("notificationId") Integer notificationId,
                   @Param("userId") Integer userId, @Param("role") String role);

    /**
     * 批量标记为已读（XML实现）
     */
    int batchMarkAsRead(@Param("ids") List<Integer> ids, @Param("userId") Integer userId, @Param("role") String role);

    /**
     * 标记用户所有未读通知为已读
     */
    @Update("UPDATE notification_read SET is_read = 1 WHERE user_id = #{userId} AND role = #{role} AND is_read = 0")
    int markAllAsRead(@Param("userId") Integer userId, @Param("role") String role);

    /**
     * 用户删除单条通知（删除 notification_read 记录，通知本体不变）
     */
    @Delete("DELETE FROM notification_read WHERE notification_id = #{notificationId} " +
            "AND user_id = #{userId} AND role = #{role}")
    int deleteUserReadRecord(@Param("notificationId") Integer notificationId,
                             @Param("userId") Integer userId, @Param("role") String role);

    /**
     * 用户批量删除通知（XML实现，删除 notification_read 记录）
     */
    int batchDeleteUserReadRecords(@Param("ids") List<Integer> ids,
                                    @Param("userId") Integer userId, @Param("role") String role);

    /**
     * 统计用户未读通知数量
     */
    @Select("SELECT COUNT(*) FROM notification_read WHERE user_id = #{userId} AND role = #{role} AND is_read = 0")
    int countUnreadForUser(@Param("userId") Integer userId, @Param("role") String role);

    // ==================== 查询 ====================

    /**
     * 查询所有通知（管理后台，XML实现，支持多条件动态查询）
     */
    List<Notification> selectAll(Notification notification);

    /**
     * 查询某用户的所有通知（通过 notification_read 关联）
     */
    @Select("SELECT n.*, a.name AS sender_name, nr.is_read " +
            "FROM notification_read nr " +
            "INNER JOIN notification n ON nr.notification_id = n.id " +
            "LEFT JOIN admin a ON n.sender_id = a.id " +
            "WHERE nr.user_id = #{userId} AND nr.role = #{role} " +
            "ORDER BY CASE n.priority WHEN 'HIGH' THEN 1 WHEN 'NORMAL' THEN 2 WHEN 'LOW' THEN 3 END, " +
            "nr.is_read ASC, n.create_time DESC")
    List<Notification> selectByUserId(@Param("userId") Integer userId, @Param("role") String role);

    /**
     * 查询某用户的最新N条通知
     */
    @Select("SELECT n.*, a.name AS sender_name, nr.is_read " +
            "FROM notification_read nr " +
            "INNER JOIN notification n ON nr.notification_id = n.id " +
            "LEFT JOIN admin a ON n.sender_id = a.id " +
            "WHERE nr.user_id = #{userId} AND nr.role = #{role} " +
            "ORDER BY CASE n.priority WHEN 'HIGH' THEN 1 WHEN 'NORMAL' THEN 2 WHEN 'LOW' THEN 3 END, " +
            "nr.is_read ASC, n.create_time DESC " +
            "LIMIT #{limit}")
    List<Notification> selectLatestByUserId(@Param("userId") Integer userId, @Param("role") String role, @Param("limit") Integer limit);

    /**
     * 查询某用户的未读通知
     */
    @Select("SELECT n.*, a.name AS sender_name, 0 AS is_read " +
            "FROM notification_read nr " +
            "INNER JOIN notification n ON nr.notification_id = n.id " +
            "LEFT JOIN admin a ON n.sender_id = a.id " +
            "WHERE nr.user_id = #{userId} AND nr.role = #{role} AND nr.is_read = 0 " +
            "ORDER BY CASE n.priority WHEN 'HIGH' THEN 1 WHEN 'NORMAL' THEN 2 WHEN 'LOW' THEN 3 END, " +
            "n.create_time DESC")
    List<Notification> selectUnreadByUserId(@Param("userId") Integer userId, @Param("role") String role);

    /**
     * 查询某用户的已读通知
     */
    @Select("SELECT n.*, a.name AS sender_name, 1 AS is_read " +
            "FROM notification_read nr " +
            "INNER JOIN notification n ON nr.notification_id = n.id " +
            "LEFT JOIN admin a ON n.sender_id = a.id " +
            "WHERE nr.user_id = #{userId} AND nr.role = #{role} AND nr.is_read = 1 " +
            "ORDER BY n.create_time DESC")
    List<Notification> selectReadByUserId(@Param("userId") Integer userId, @Param("role") String role);

    /**
     * 分页查询某用户的通知（XML实现，支持isRead/type筛选）
     */
    List<Notification> selectPageByUser(@Param("userId") Integer userId, @Param("role") String role,
                                        @Param("isRead") Integer isRead, @Param("type") String type);

    /**
     * 管理员"我的通知"分页查询（XML实现）：
     *   管理员只能看到自己的收件记录（等同于员工的 my-page）
     */
    List<Notification> selectAllForAdmin(@Param("filter") Notification filter,
                                         @Param("currentAdminId") Integer currentAdminId,
                                         @Param("isSuper") Integer isSuper);

    /**
     * 管理员通知管理面板：查询所有由管理员（sender_id IS NOT NULL）发送的通知（XML实现）
     */
    List<Notification> selectAdminSentNotifications(@Param("filter") Notification filter);

    // ==================== 统计与工具 ====================

    /**
     * 根据发送者ID查询通知
     */
    @Select("SELECT * FROM notification WHERE sender_id = #{senderId} ORDER BY create_time DESC")
    List<Notification> selectBySenderId(Integer senderId);

    /**
     * 查询所有公告（发给所有人的通知）
     */
    @Select("SELECT * FROM notification WHERE target_type = 'ALL' ORDER BY create_time DESC")
    List<Notification> selectAllNotifications();

    /**
     * 查询某类型的通知数量
     */
    @Select("SELECT COUNT(*) FROM notification WHERE type = #{type}")
    int countByType(String type);

    /**
     * 统计通知总数
     */
    @Select("SELECT COUNT(*) FROM notification")
    int countAll();

    /**
     * 删除旧通知（超过指定天数，CASCADE 自动清理 notification_read）
     */
    @Delete("DELETE FROM notification WHERE create_time < DATE_SUB(NOW(), INTERVAL #{days} DAY)")
    int deleteOldNotifications(Integer days);

    /**
     * 查询某时间段内的通知
     */
    @Select("SELECT * FROM notification WHERE create_time >= #{startDate} AND create_time <= #{endDate} " +
            "ORDER BY create_time DESC")
    List<Notification> selectByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    /**
     * 获取通知统计（按类型分组）
     */
    @Select("SELECT type, COUNT(*) AS count " +
            "FROM notification " +
            "GROUP BY type")
    List<java.util.Map<String, Object>> getNotificationStats();
}
