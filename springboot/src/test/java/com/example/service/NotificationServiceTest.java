package com.example.service;

import com.example.entity.Notification;
import com.example.exception.CustomException;
import com.example.mapper.NotificationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * NotificationService 单元测试
 * 测试通知发送、管理和统计功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("通知服务测试")
class NotificationServiceTest {

    @Mock
    private NotificationMapper notificationMapper;

    @InjectMocks
    private NotificationService notificationService;

    private Notification notification;

    @BeforeEach
    void setUp() {
        notification = new Notification();
        notification.setId(1);
        notification.setTitle("系统维护通知");
        notification.setContent("系统将于今晚22:00-23:00进行维护");
        notification.setTargetType("ALL");
        notification.setType("SYSTEM");
        notification.setPriority("HIGH");
        notification.setSenderId(1);
        notification.setSenderName("管理员");
        notification.setIsRead(0);
    }

    // ==================== sendNotification 测试 ====================

    @Test
    @DisplayName("发送通知 - 成功")
    void sendNotification_Success() {
        // Arrange
        when(notificationMapper.insert(any(Notification.class))).thenReturn(1);

        // Act
        notificationService.sendNotification(notification);

        // Assert
        verify(notificationMapper).insert(any(Notification.class));
    }

    @Test
    @DisplayName("发送通知 - 通知为空抛异常")
    void sendNotification_NullNotification_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> notificationService.sendNotification(null));

        assertEquals("通知信息不能为空", exception.getMessage());
        verify(notificationMapper, never()).insert(any(Notification.class));
    }

    @Test
    @DisplayName("发送通知 - 标题为空抛异常")
    void sendNotification_NullTitle_ThrowsException() {
        // Arrange
        notification.setTitle(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> notificationService.sendNotification(notification));

        assertEquals("通知标题不能为空", exception.getMessage());
        verify(notificationMapper, never()).insert(any(Notification.class));
    }

    @Test
    @DisplayName("发送通知 - 内容为空抛异常")
    void sendNotification_NullContent_ThrowsException() {
        // Arrange
        notification.setContent(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> notificationService.sendNotification(notification));

        assertEquals("通知内容不能为空", exception.getMessage());
        verify(notificationMapper, never()).insert(any(Notification.class));
    }

    @Test
    @DisplayName("发送通知 - 目标类型为空抛异常")
    void sendNotification_NullTargetType_ThrowsException() {
        // Arrange
        notification.setTargetType(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> notificationService.sendNotification(notification));

        assertEquals("目标类型不能为空", exception.getMessage());
        verify(notificationMapper, never()).insert(any(Notification.class));
    }

    // ==================== sendToAll 测试 ====================

    @Test
    @DisplayName("发送全体通知 - 成功")
    void sendToAll_Success() {
        // Arrange
        when(notificationMapper.insert(any(Notification.class))).thenReturn(1);

        // Act
        notificationService.sendToAll("重要通知", "请全体员工参加周五培训", 1, "管理员");

        // Assert
        verify(notificationMapper).insert(argThat(n -> 
            "重要通知".equals(n.getTitle()) 
            && "ALL".equals(n.getTargetType())
            && "SYSTEM".equals(n.getType())
            && "HIGH".equals(n.getPriority())
        ));
    }

    // ==================== sendToUser 测试 ====================

    @Test
    @DisplayName("发送个人通知 - 成功")
    void sendToUser_Success() {
        // Arrange
        when(notificationMapper.insert(any(Notification.class))).thenReturn(1);

        // Act
        notificationService.sendToUser("请假审批通知", "您的请假申请已批准", 2, "EMPLOYEE", 1, "管理员");

        // Assert
        verify(notificationMapper).insert(argThat(n -> 
            "请假审批通知".equals(n.getTitle()) 
            && "PERSONAL".equals(n.getTargetType())
            && Integer.valueOf(2).equals(n.getTargetId())
            && "EMPLOYEE".equals(n.getTargetRole())
        ));
    }

    // ==================== getNotificationById 测试 ====================

    @Test
    @DisplayName("根据ID查询通知 - 成功")
    void getNotificationById_Success() {
        // Arrange
        when(notificationMapper.selectById(1)).thenReturn(notification);

        // Act
        Notification result = notificationService.getNotificationById(1, null);

        // Assert
        assertNotNull(result);
        assertEquals("系统维护通知", result.getTitle());
        verify(notificationMapper).selectById(1);
    }

    @Test
    @DisplayName("根据ID查询通知 - 通知不存在抛异常")
    void getNotificationById_NotExists_ThrowsException() {
        // Arrange
        when(notificationMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> notificationService.getNotificationById(999, null));

        assertEquals("通知不存在", exception.getMessage());
    }

    // ==================== deleteNotification 测试 ====================

    @Test
    @DisplayName("删除通知 - 成功")
    void deleteNotification_Success() {
        // Arrange
        when(notificationMapper.selectById(1)).thenReturn(notification);
        when(notificationMapper.deleteById(1)).thenReturn(1);

        // Act
        notificationService.deleteNotification(1, null);

        // Assert
        verify(notificationMapper).deleteById(1);
    }

    @Test
    @DisplayName("删除通知 - ID为空抛异常")
    void deleteNotification_NullId_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> notificationService.deleteNotification(null, null));

        assertEquals("通知ID不能为空", exception.getMessage());
        verify(notificationMapper, never()).deleteById(anyInt());
    }

    // ==================== markAsRead 测试 ====================

    @Test
    @DisplayName("标记通知为已读 - 成功")
    void markAsRead_Success() {
        // Arrange
        when(notificationMapper.markAsRead(1)).thenReturn(1);

        // Act
        notificationService.markAsRead(1, null);

        // Assert
        verify(notificationMapper).markAsRead(1);
    }

    // ==================== markAllAsRead 测试 ====================

    @Test
    @DisplayName("标记所有通知为已读 - 成功")
    void markAllAsRead_Success() {
        // Arrange
        when(notificationMapper.markAllAsReadByTargetId(1, "EMPLOYEE")).thenReturn(1);

        // Act
        notificationService.markAllAsRead(1, "EMPLOYEE");

        // Assert
        verify(notificationMapper).markAllAsReadByTargetId(1, "EMPLOYEE");
    }

    // ==================== getUnreadNotifications 测试 ====================

    @Test
    @DisplayName("查询未读通知 - 成功")
    void getUnreadNotifications_Success() {
        // Arrange
        List<Notification> notifications = Arrays.asList(notification);
        when(notificationMapper.selectUnreadByUserId(1, "EMPLOYEE")).thenReturn(notifications);

        // Act
        List<Notification> result = notificationService.getUnreadNotifications(1, "EMPLOYEE");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(notificationMapper).selectUnreadByUserId(1, "EMPLOYEE");
    }

    // ==================== countUnread 测试 ====================

    @Test
    @DisplayName("统计未读通知数量 - 成功")
    void countUnread_Success() {
        // Arrange
        when(notificationMapper.countUnreadByUserId(1, "EMPLOYEE")).thenReturn(5);

        // Act
        int result = notificationService.countUnread(1, "EMPLOYEE");

        // Assert
        assertEquals(5, result);
        verify(notificationMapper).countUnreadByUserId(1, "EMPLOYEE");
    }

    @Test
    @DisplayName("统计未读通知数量 - 用户ID为空返回0")
    void countUnread_NullUserId_ReturnsZero() {
        // Act
        int result = notificationService.countUnread(null, "EMPLOYEE");

        // Assert
        assertEquals(0, result);
        verify(notificationMapper, never()).countUnreadByUserId(anyInt(), anyString());
    }

    // ==================== countAll 测试 ====================

    @Test
    @DisplayName("统计通知总数 - 成功")
    void countAll_Success() {
        // Arrange
        when(notificationMapper.countAll()).thenReturn(100);

        // Act
        int result = notificationService.countAll();

        // Assert
        assertEquals(100, result);
        verify(notificationMapper).countAll();
    }

    // ==================== clearOldNotifications 测试 ====================

    @Test
    @DisplayName("清理旧通知 - 成功")
    void clearOldNotifications_Success() {
        // Arrange
        when(notificationMapper.deleteOldNotifications(30)).thenReturn(10);

        // Act
        int result = notificationService.clearOldNotifications(30);

        // Assert
        assertEquals(10, result);
        verify(notificationMapper).deleteOldNotifications(30);
    }

    @Test
    @DisplayName("清理旧通知 - 使用默认天数")
    void clearOldNotifications_DefaultDays() {
        // Arrange
        when(notificationMapper.deleteOldNotifications(30)).thenReturn(5);

        // Act
        int result = notificationService.clearOldNotifications(null);

        // Assert
        assertEquals(5, result);
        verify(notificationMapper).deleteOldNotifications(30);
    }
}
