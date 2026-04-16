package com.example.service;

import com.example.entity.LeaveRequest;
import com.example.exception.CustomException;
import com.example.mapper.LeaveRequestMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * LeaveRequestService 单元测试
 * 测试重点：请假申请、审批流程、状态转换、统计功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("请假申请服务Service测试")
class LeaveRequestServiceTest {

    @Mock
    private LeaveRequestMapper leaveRequestMapper;
    
    @Mock
    private com.example.utils.SystemTimeUtil systemTimeUtil;
    
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private LeaveRequestService leaveRequestService;

    private LeaveRequest leaveRequest;

    @BeforeEach
    void setUp() {
        leaveRequest = new LeaveRequest();
        leaveRequest.setId(1);
        leaveRequest.setEmployeeId(1);
        leaveRequest.setEmployeeName("张三");
        leaveRequest.setLeaveType("SICK");
        leaveRequest.setStartDate("2024-02-01");
        leaveRequest.setEndDate("2024-02-03");
        leaveRequest.setDays(new BigDecimal("3"));
        leaveRequest.setReason("感冒发烧需要休息");
        leaveRequest.setStatus("PENDING");
    }

    // ==================== submitLeaveRequest 测试 ====================

    @Test
    @DisplayName("提交请假申请 - 成功")
    void submitLeaveRequest_Success() {
        // Arrange
        leaveRequest.setStartDate("2024-03-15");
        leaveRequest.setEndDate("2024-03-17");
        
        when(systemTimeUtil.now()).thenReturn(java.time.LocalDateTime.of(2024, 3, 1, 0, 0));
        when(leaveRequestMapper.checkConflict(anyInt(), anyString(), anyString())).thenReturn(0);
        when(leaveRequestMapper.insert(any(LeaveRequest.class))).thenReturn(1);

        // Act
        leaveRequestService.submitLeaveRequest(leaveRequest);

        // Assert
        verify(leaveRequestMapper).checkConflict(1, "2024-03-15", "2024-03-17");
        verify(leaveRequestMapper).insert(any(LeaveRequest.class));
    }
    
    @Test
    @DisplayName("提交请假申请 - 不能申请过去的日期")
    void submitLeaveRequest_PastDate_ThrowsException() {
        // Arrange
        leaveRequest.setStartDate("2024-01-15");
        leaveRequest.setEndDate("2024-01-17");
        
        when(systemTimeUtil.now()).thenReturn(java.time.LocalDateTime.of(2024, 3, 1, 0, 0));
        
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.submitLeaveRequest(leaveRequest));

        assertEquals("不能申请过去的日期", exception.getMessage());
        verify(leaveRequestMapper, never()).insert(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("提交请假申请 - 请假信息为空抛异常")
    void submitLeaveRequest_NullRequest_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.submitLeaveRequest(null));

        assertEquals("请假申请信息不能为空", exception.getMessage());
        verify(leaveRequestMapper, never()).insert(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("提交请假申请 - 员工ID为空抛异常")
    void submitLeaveRequest_NullEmployeeId_ThrowsException() {
        // Arrange
        leaveRequest.setEmployeeId(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.submitLeaveRequest(leaveRequest));

        assertEquals("员工ID不能为空", exception.getMessage());
        verify(leaveRequestMapper, never()).insert(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("提交请假申请 - 结束日期早于开始日期抛异常")
    void submitLeaveRequest_InvalidDateRange_ThrowsException() {
        // Arrange
        leaveRequest.setStartDate("2024-02-03");
        leaveRequest.setEndDate("2024-02-01");
        
        when(systemTimeUtil.now()).thenReturn(java.time.LocalDateTime.of(2024, 1, 1, 0, 0));

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.submitLeaveRequest(leaveRequest));

        assertEquals("结束日期不能早于开始日期", exception.getMessage());
        verify(leaveRequestMapper, never()).insert(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("提交请假申请 - 时间段有冲突抛异常")
    void submitLeaveRequest_HasConflict_ThrowsException() {
        // Arrange
        leaveRequest.setStartDate("2024-03-15");
        leaveRequest.setEndDate("2024-03-17");
        
        when(systemTimeUtil.now()).thenReturn(java.time.LocalDateTime.of(2024, 3, 1, 0, 0));
        when(leaveRequestMapper.checkConflict(1, "2024-03-15", "2024-03-17")).thenReturn(1);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.submitLeaveRequest(leaveRequest));

        assertEquals("该时间段已有请假申请，请重新选择", exception.getMessage());
        verify(leaveRequestMapper, never()).insert(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("提交请假申请 - 日期格式错误抛异常")
    void submitLeaveRequest_InvalidDateFormat_ThrowsException() {
        // Arrange
        leaveRequest.setStartDate("2024/02/01");  // 错误格式

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.submitLeaveRequest(leaveRequest));

        assertEquals("日期格式错误，应为yyyy-MM-dd", exception.getMessage());
        verify(leaveRequestMapper, never()).insert(any(LeaveRequest.class));
    }

    // ==================== withdrawLeaveRequest 测试 ====================

    @Test
    @DisplayName("撤回请假申请 - 成功")
    void withdrawLeaveRequest_Success() {
        // Arrange
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);
        when(leaveRequestMapper.deleteById(1)).thenReturn(1);

        // Act
        leaveRequestService.withdrawLeaveRequest(1, 1);

        // Assert
        verify(leaveRequestMapper).selectById(1);
        verify(leaveRequestMapper).deleteById(1);
    }

    @Test
    @DisplayName("撤回请假申请 - 请假申请不存在抛异常")
    void withdrawLeaveRequest_NotExists_ThrowsException() {
        // Arrange
        when(leaveRequestMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.withdrawLeaveRequest(999, 1));

        assertEquals("请假申请不存在", exception.getMessage());
        verify(leaveRequestMapper, never()).deleteById(anyInt());
    }

    @Test
    @DisplayName("撤回请假申请 - 只能撤回自己的申请")
    void withdrawLeaveRequest_NotOwnRequest_ThrowsException() {
        // Arrange
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.withdrawLeaveRequest(1, 2));  // 不同的员工ID

        assertEquals("只能撤回自己的请假申请", exception.getMessage());
        verify(leaveRequestMapper, never()).deleteById(anyInt());
    }

    @Test
    @DisplayName("撤回请假申请 - 只能撤回待审批的申请")
    void withdrawLeaveRequest_NotPending_ThrowsException() {
        // Arrange
        leaveRequest.setStatus("APPROVED");
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.withdrawLeaveRequest(1, 1));

        assertEquals("只能撤回待审批的请假申请", exception.getMessage());
        verify(leaveRequestMapper, never()).deleteById(anyInt());
    }

    // ==================== updateLeaveRequest 测试 ====================

    @Test
    @DisplayName("修改请假申请 - 成功")
    void updateLeaveRequest_Success() {
        // Arrange
        LeaveRequest updateRequest = new LeaveRequest();
        updateRequest.setId(1);
        updateRequest.setEmployeeId(1);
        updateRequest.setStartDate("2024-02-05");
        updateRequest.setEndDate("2024-02-07");
        updateRequest.setReason("修改原因");

        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);
        when(leaveRequestMapper.updateById(any(LeaveRequest.class))).thenReturn(1);

        // Act
        leaveRequestService.updateLeaveRequest(updateRequest, 1);

        // Assert
        verify(leaveRequestMapper).selectById(1);
        verify(leaveRequestMapper).updateById(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("修改请假申请 - 只能修改自己的申请")
    void updateLeaveRequest_NotOwnRequest_ThrowsException() {
        // Arrange
        LeaveRequest updateRequest = new LeaveRequest();
        updateRequest.setId(1);
        updateRequest.setStartDate("2024-02-05");
        updateRequest.setEndDate("2024-02-07");

        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.updateLeaveRequest(updateRequest, 2));

        assertEquals("只能修改自己的请假申请", exception.getMessage());
        verify(leaveRequestMapper, never()).updateById(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("修改请假申请 - 只能修改待审批的申请")
    void updateLeaveRequest_NotPending_ThrowsException() {
        // Arrange
        leaveRequest.setStatus("APPROVED");
        LeaveRequest updateRequest = new LeaveRequest();
        updateRequest.setId(1);
        updateRequest.setStartDate("2024-02-05");
        updateRequest.setEndDate("2024-02-07");

        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.updateLeaveRequest(updateRequest, 1));

        assertEquals("只能修改待审批的请假申请", exception.getMessage());
        verify(leaveRequestMapper, never()).updateById(any(LeaveRequest.class));
    }

    // ==================== approveLeaveRequest 测试 ====================

    @Test
    @DisplayName("审批通过请假申请 - 成功")
    void approveLeaveRequest_Success() {
        // Arrange
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);
        when(leaveRequestMapper.approve(any(LeaveRequest.class))).thenReturn(1);

        // Act
        leaveRequestService.approveLeaveRequest(1, 10, "李经理", "同意");

        // Assert
        verify(leaveRequestMapper).selectById(1);
        verify(leaveRequestMapper).approve(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("审批通过请假申请 - 请假申请不存在抛异常")
    void approveLeaveRequest_NotExists_ThrowsException() {
        // Arrange
        when(leaveRequestMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.approveLeaveRequest(999, 10, "李经理", "同意"));

        assertEquals("请假申请不存在", exception.getMessage());
        verify(leaveRequestMapper, never()).approve(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("审批通过请假申请 - 已审批无法重复操作")
    void approveLeaveRequest_AlreadyApproved_ThrowsException() {
        // Arrange
        leaveRequest.setStatus("APPROVED");
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.approveLeaveRequest(1, 10, "李经理", "同意"));

        assertEquals("该请假申请已审批，无法重复操作", exception.getMessage());
        verify(leaveRequestMapper, never()).approve(any(LeaveRequest.class));
    }

    // ==================== rejectLeaveRequest 测试 ====================

    @Test
    @DisplayName("拒绝请假申请 - 成功")
    void rejectLeaveRequest_Success() {
        // Arrange
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);
        when(leaveRequestMapper.approve(any(LeaveRequest.class))).thenReturn(1);

        // Act
        leaveRequestService.rejectLeaveRequest(1, 10, "李经理", "工作繁忙，暂不批准");

        // Assert
        verify(leaveRequestMapper).selectById(1);
        verify(leaveRequestMapper).approve(any(LeaveRequest.class));
    }

    @Test
    @DisplayName("拒绝请假申请 - 拒绝原因为空抛异常")
    void rejectLeaveRequest_EmptyComment_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.rejectLeaveRequest(1, 10, "李经理", ""));

        assertEquals("拒绝原因不能为空", exception.getMessage());
        verify(leaveRequestMapper, never()).approve(any(LeaveRequest.class));
    }

    // ==================== getLeaveRequestById 测试 ====================

    @Test
    @DisplayName("根据ID查询请假申请 - 成功")
    void getLeaveRequestById_Success() {
        // Arrange
        when(leaveRequestMapper.selectById(1)).thenReturn(leaveRequest);

        // Act
        LeaveRequest result = leaveRequestService.getLeaveRequestById(1);

        // Assert
        assertNotNull(result);
        assertEquals("SICK", result.getLeaveType());
        verify(leaveRequestMapper).selectById(1);
    }

    @Test
    @DisplayName("根据ID查询请假申请 - 请假申请不存在抛异常")
    void getLeaveRequestById_NotExists_ThrowsException() {
        // Arrange
        when(leaveRequestMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> leaveRequestService.getLeaveRequestById(999));

        assertEquals("请假申请不存在", exception.getMessage());
    }

    // ==================== getEmployeeLeaveRequests 测试 ====================

    @Test
    @DisplayName("查询员工请假记录 - 成功")
    void getEmployeeLeaveRequests_Success() {
        // Arrange
        List<LeaveRequest> requests = Arrays.asList(leaveRequest);
        when(leaveRequestMapper.selectByEmployeeId(1)).thenReturn(requests);

        // Act
        List<LeaveRequest> result = leaveRequestService.getEmployeeLeaveRequests(1);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(leaveRequestMapper).selectByEmployeeId(1);
    }

    // ==================== getPendingLeaveRequests 测试 ====================

    @Test
    @DisplayName("查询待审批请假申请 - 成功")
    void getPendingLeaveRequests_Success() {
        // Arrange
        List<LeaveRequest> requests = Arrays.asList(leaveRequest);
        when(leaveRequestMapper.selectPendingRequests()).thenReturn(requests);

        // Act
        List<LeaveRequest> result = leaveRequestService.getPendingLeaveRequests();

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(leaveRequestMapper).selectPendingRequests();
    }

    // ==================== getEmployeeYearlyLeaveDays 测试 ====================

    @Test
    @DisplayName("统计员工年度请假天数 - 成功")
    void getEmployeeYearlyLeaveDays_Success() {
        // Arrange
        when(leaveRequestMapper.sumDaysByEmployeeIdAndYear(1, 2024)).thenReturn(15.0);

        // Act
        double result = leaveRequestService.getEmployeeYearlyLeaveDays(1, 2024);

        // Assert
        assertEquals(15.0, result);
        verify(leaveRequestMapper).sumDaysByEmployeeIdAndYear(1, 2024);
    }

    @Test
    @DisplayName("统计员工年度请假天数 - 无记录返回0")
    void getEmployeeYearlyLeaveDays_NoRecords_ReturnsZero() {
        // Arrange
        when(leaveRequestMapper.sumDaysByEmployeeIdAndYear(1, 2024)).thenReturn(null);

        // Act
        double result = leaveRequestService.getEmployeeYearlyLeaveDays(1, 2024);

        // Assert
        assertEquals(0.0, result);
    }

    // ==================== countPendingRequests 测试 ====================

    @Test
    @DisplayName("统计待审批数量 - 成功")
    void countPendingRequests_Success() {
        // Arrange
        when(leaveRequestMapper.countPending()).thenReturn(5);

        // Act
        int result = leaveRequestService.countPendingRequests();

        // Assert
        assertEquals(5, result);
        verify(leaveRequestMapper).countPending();
    }

    // ==================== getEmployeeLeaveStats 测试 ====================

    @Test
    @DisplayName("统计员工请假情况 - 成功")
    void getEmployeeLeaveStats_Success() {
        // Arrange
        List<LeaveRequest> pendingRequests = Arrays.asList(leaveRequest);
        List<LeaveRequest> approvedRequests = Arrays.asList(leaveRequest, leaveRequest);
        
        when(leaveRequestMapper.sumDaysByEmployeeIdAndYear(1, 2024)).thenReturn(15.0);
        when(leaveRequestMapper.selectPendingByEmployeeId(1)).thenReturn(pendingRequests);
        when(leaveRequestMapper.selectApprovedByEmployeeId(1)).thenReturn(approvedRequests);

        // Act
        Map<String, Object> stats = leaveRequestService.getEmployeeLeaveStats(1, 2024);

        // Assert
        assertNotNull(stats);
        assertEquals(1, stats.get("employeeId"));
        assertEquals(2024, stats.get("year"));
        assertEquals(15.0, stats.get("totalLeaveDays"));
        assertEquals(1, stats.get("pendingCount"));
        assertEquals(2, stats.get("approvedCount"));
    }
}
