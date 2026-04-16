package com.example.service;

import com.example.entity.AbsenceRecord;
import com.example.exception.CustomException;
import com.example.mapper.AbsenceRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * AbsenceRecordService 单元测试
 * 测试缺勤记录的管理和统计功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("缺勤记录服务测试")
class AbsenceRecordServiceTest {

    @Mock
    private AbsenceRecordMapper absenceRecordMapper;

    @InjectMocks
    private AbsenceRecordService absenceRecordService;

    private AbsenceRecord absenceRecord;

    @BeforeEach
    void setUp() {
        absenceRecord = new AbsenceRecord();
        absenceRecord.setId(1);
        absenceRecord.setEmployeeId(1);
        absenceRecord.setEmployeeName("张三");
        absenceRecord.setAbsenceDate("2024-02-01");
        absenceRecord.setAbsenceType("LATE");
        absenceRecord.setReason("交通堵塞");
    }

    // ==================== addAbsenceRecord 测试 ====================

    @Test
    @DisplayName("添加缺勤记录 - 成功")
    void addAbsenceRecord_Success() {
        // Arrange
        when(absenceRecordMapper.checkExist(1, "2024-02-01", "LATE")).thenReturn(0);
        when(absenceRecordMapper.insert(any(AbsenceRecord.class))).thenReturn(1);

        // Act
        absenceRecordService.addAbsenceRecord(absenceRecord);

        // Assert
        verify(absenceRecordMapper).checkExist(1, "2024-02-01", "LATE");
        verify(absenceRecordMapper).insert(any(AbsenceRecord.class));
    }

    @Test
    @DisplayName("添加缺勤记录 - 记录为空抛异常")
    void addAbsenceRecord_NullRecord_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.addAbsenceRecord(null));

        assertEquals("缺勤记录信息不能为空", exception.getMessage());
        verify(absenceRecordMapper, never()).insert(any(AbsenceRecord.class));
    }

    @Test
    @DisplayName("添加缺勤记录 - 员工ID为空抛异常")
    void addAbsenceRecord_NullEmployeeId_ThrowsException() {
        // Arrange
        absenceRecord.setEmployeeId(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.addAbsenceRecord(absenceRecord));

        assertEquals("员工ID不能为空", exception.getMessage());
        verify(absenceRecordMapper, never()).insert(any(AbsenceRecord.class));
    }

    @Test
    @DisplayName("添加缺勤记录 - 日期已存在抛异常")
    void addAbsenceRecord_DateExists_ThrowsException() {
        // Arrange
        when(absenceRecordMapper.checkExist(1, "2024-02-01", "LATE")).thenReturn(1);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.addAbsenceRecord(absenceRecord));

        assertEquals("该员工在该日期已有相同类型的缺勤记录", exception.getMessage());
        verify(absenceRecordMapper, never()).insert(any(AbsenceRecord.class));
    }

    @Test
    @DisplayName("添加缺勤记录 - 缺勤类型不合法抛异常")
    void addAbsenceRecord_InvalidType_ThrowsException() {
        // Arrange
        absenceRecord.setAbsenceType("INVALID");

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.addAbsenceRecord(absenceRecord));

        assertEquals("缺勤类型不正确，仅允许：LATE/EARLY/ABSENT/OTHER", exception.getMessage());
        verify(absenceRecordMapper, never()).insert(any(AbsenceRecord.class));
    }

    // ==================== updateAbsenceRecord 测试 ====================

    @Test
    @DisplayName("更新缺勤记录 - 成功")
    void updateAbsenceRecord_Success() {
        // Arrange
        when(absenceRecordMapper.selectById(1)).thenReturn(absenceRecord);
        when(absenceRecordMapper.updateById(any(AbsenceRecord.class))).thenReturn(1);

        // Act
        absenceRecordService.updateAbsenceRecord(absenceRecord);

        // Assert
        verify(absenceRecordMapper).selectById(1);
        verify(absenceRecordMapper).updateById(any(AbsenceRecord.class));
    }

    @Test
    @DisplayName("更新缺勤记录 - 局部更新（只传reason/remark）")
    void updateAbsenceRecord_PartialUpdate_PreservesExistingFields() {
        // Arrange - existing record has all fields populated
        when(absenceRecordMapper.selectById(1)).thenReturn(absenceRecord);
        when(absenceRecordMapper.updateById(any(AbsenceRecord.class))).thenReturn(1);

        // Only send id + reason + remark (like TC-5.2-001)
        AbsenceRecord patch = new AbsenceRecord();
        patch.setId(1);
        patch.setReason("地铁故障已发证明");
        patch.setRemark("迟到25分钟，已提供证明");

        // Act
        absenceRecordService.updateAbsenceRecord(patch);

        // Assert - updateById should be called with the merged record (employeeId still 1, not null)
        verify(absenceRecordMapper).updateById(argThat(r ->
                r.getEmployeeId() != null &&
                r.getEmployeeId().equals(1) &&
                "地铁故障已发证明".equals(r.getReason()) &&
                "迟到25分钟，已提供证明".equals(r.getRemark())
        ));
    }

    @Test
    @DisplayName("更新缺勤记录 - 记录不存在抛异常")
    void updateAbsenceRecord_NotExists_ThrowsException() {
        // Arrange
        when(absenceRecordMapper.selectById(999)).thenReturn(null);
        absenceRecord.setId(999);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.updateAbsenceRecord(absenceRecord));

        assertEquals("缺勤记录不存在", exception.getMessage());
        verify(absenceRecordMapper, never()).updateById(any(AbsenceRecord.class));
    }

    // ==================== deleteAbsenceRecord 测试 ====================

    @Test
    @DisplayName("删除缺勤记录 - 成功")
    void deleteAbsenceRecord_Success() {
        // Arrange
        when(absenceRecordMapper.deleteById(1)).thenReturn(1);

        // Act
        absenceRecordService.deleteAbsenceRecord(1);

        // Assert
        verify(absenceRecordMapper).deleteById(1);
    }

    @Test
    @DisplayName("删除缺勤记录 - ID为空抛异常")
    void deleteAbsenceRecord_NullId_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.deleteAbsenceRecord(null));

        assertEquals("记录ID不能为空", exception.getMessage());
        verify(absenceRecordMapper, never()).deleteById(anyInt());
    }

    // ==================== getAbsenceRecordById 测试 ====================

    @Test
    @DisplayName("根据ID查询缺勤记录 - 成功")
    void getAbsenceRecordById_Success() {
        // Arrange
        when(absenceRecordMapper.selectById(1)).thenReturn(absenceRecord);

        // Act
        AbsenceRecord result = absenceRecordService.getAbsenceRecordById(1);

        // Assert
        assertNotNull(result);
        assertEquals("LATE", result.getAbsenceType());
        verify(absenceRecordMapper).selectById(1);
    }

    @Test
    @DisplayName("根据ID查询缺勤记录 - 记录不存在抛异常")
    void getAbsenceRecordById_NotExists_ThrowsException() {
        // Arrange
        when(absenceRecordMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> absenceRecordService.getAbsenceRecordById(999));

        assertEquals("缺勤记录不存在", exception.getMessage());
    }

    // ==================== getEmployeeAbsenceRecords 测试 ====================

    @Test
    @DisplayName("查询员工缺勤记录 - 成功")
    void getEmployeeAbsenceRecords_Success() {
        // Arrange
        List<AbsenceRecord> records = Arrays.asList(absenceRecord);
        when(absenceRecordMapper.selectByEmployeeId(1)).thenReturn(records);

        // Act
        List<AbsenceRecord> result = absenceRecordService.getEmployeeAbsenceRecords(1);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(absenceRecordMapper).selectByEmployeeId(1);
    }

    // ==================== countEmployeeAbsence 测试 ====================

    @Test
    @DisplayName("统计员工缺勤次数 - 成功")
    void countEmployeeAbsence_Success() {
        // Arrange
        when(absenceRecordMapper.countByEmployeeId(1)).thenReturn(5);

        // Act
        int result = absenceRecordService.countEmployeeAbsence(1);

        // Assert
        assertEquals(5, result);
        verify(absenceRecordMapper).countByEmployeeId(1);
    }

    // ==================== countByType 测试 ====================

    @Test
    @DisplayName("按类型统计缺勤次数 - 成功")
    void countByType_Success() {
        // Arrange
        when(absenceRecordMapper.countByEmployeeIdAndType(1, "LATE")).thenReturn(3);

        // Act
        int result = absenceRecordService.countByType(1, "LATE");

        // Assert
        assertEquals(3, result);
        verify(absenceRecordMapper).countByEmployeeIdAndType(1, "LATE");
    }

    // ==================== getEmployeeAbsenceStats 测试 ====================

    @Test
    @DisplayName("获取员工缺勤统计 - 成功")
    void getEmployeeAbsenceStats_Success() {
        // Arrange
        when(absenceRecordMapper.countByEmployeeIdAndYear(1, 2024)).thenReturn(10);
        when(absenceRecordMapper.countByEmployeeIdAndType(1, "LATE")).thenReturn(3);
        when(absenceRecordMapper.countByEmployeeIdAndType(1, "EARLY")).thenReturn(2);
        when(absenceRecordMapper.countByEmployeeIdAndType(1, "ABSENT")).thenReturn(1);
        when(absenceRecordMapper.countByEmployeeIdAndType(1, "OTHER")).thenReturn(4);

        // Act
        Map<String, Object> stats = absenceRecordService.getEmployeeAbsenceStats(1, 2024);

        // Assert
        assertNotNull(stats);
        assertEquals(1, stats.get("employeeId"));
        assertEquals(2024, stats.get("year"));
        assertEquals(10, stats.get("totalCount"));
        assertEquals(3, stats.get("lateCount"));
        assertEquals(2, stats.get("earlyLeaveCount"));
        assertEquals(1, stats.get("absentCount"));
        assertEquals(4, stats.get("leaveCount"));
    }
}
