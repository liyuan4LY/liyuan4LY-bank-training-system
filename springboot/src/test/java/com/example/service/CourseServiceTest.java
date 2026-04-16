package com.example.service;

import com.example.entity.Course;
import com.example.entity.Employee;
import com.example.entity.EmployeeCourse;
import com.example.exception.CustomException;
import com.example.mapper.CourseMapper;
import com.example.mapper.EmployeeCourseMapper;
import com.example.mapper.EmployeeMapper;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * CourseService 单元测试
 * 测试重点：课程管理、选课逻辑、容量控制、统计功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("课程服务Service测试")
class CourseServiceTest {

    @Mock
    private CourseMapper courseMapper;

    @Mock
    private EmployeeCourseMapper employeeCourseMapper;

    @Mock
    private EmployeeMapper employeeMapper;
    
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CourseService courseService;

    private Course course;
    private EmployeeCourse employeeCourse;
    private Employee employee;

    @BeforeEach
    void setUp() {
        course = new Course();
        course.setId(1);
        course.setName("Java编程基础");
        course.setNo("COURSE001");
        course.setDescription("Java编程入门课程");
        course.setTeacher("张老师");
        course.setLocation("培训室1");
        course.setStartDate("2024-02-01");
        course.setEndDate("2024-02-28");
        course.setCapacity(30);
        course.setEnrolled(10);
        course.setStatus("ACTIVE");

        employee = new Employee();
        employee.setId(1);
        employee.setUsername("E001");
        employee.setName("张三");

        employeeCourse = new EmployeeCourse();
        employeeCourse.setId(1);
        employeeCourse.setEmployeeId(1);
        employeeCourse.setCourseId(1);
        employeeCourse.setName("Java编程基础");
        employeeCourse.setNo("COURSE001");
    }

    // ==================== addCourse 测试 ====================

    @Test
    @DisplayName("添加课程 - 成功")
    void addCourse_Success() {
        // Arrange
        Course newCourse = new Course();
        newCourse.setName("Python编程");
        newCourse.setNo("COURSE002");

        when(courseMapper.selectByNo("COURSE002")).thenReturn(null);
        when(courseMapper.insert(any(Course.class))).thenReturn(1);

        // Act
        courseService.add(newCourse);

        // Assert
        verify(courseMapper).selectByNo("COURSE002");
        verify(courseMapper).insert(any(Course.class));
    }

    @Test
    @DisplayName("添加课程 - 课程编号已存在抛异常")
    void addCourse_CourseNoExists_ThrowsException() {
        // Arrange
        Course newCourse = new Course();
        newCourse.setName("Java编程基础");
        newCourse.setNo("COURSE001");

        when(courseMapper.selectByNo("COURSE001")).thenReturn(course);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.add(newCourse));

        assertEquals("课程编号已存在", exception.getMessage());
        verify(courseMapper, never()).insert(any(Course.class));
    }

    @Test
    @DisplayName("添加课程 - 课程信息为空抛异常")
    void addCourse_NullCourse_ThrowsException() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.add(null));

        assertEquals("课程信息不能为空", exception.getMessage());
        verify(courseMapper, never()).insert(any(Course.class));
    }

    // ==================== updateCourse 测试 ====================

    @Test
    @DisplayName("更新课程 - 成功")
    void updateCourse_Success() {
        // Arrange
        Course updateCourse = new Course();
        updateCourse.setId(1);
        updateCourse.setName("Java编程进阶");

        when(courseMapper.selectById(1)).thenReturn(course);
        when(courseMapper.updateById(updateCourse)).thenReturn(1);

        // Act
        courseService.updateById(updateCourse);

        // Assert
        verify(courseMapper).selectById(1);
        verify(courseMapper).updateById(updateCourse);
    }

    @Test
    @DisplayName("更新课程 - 课程不存在抛异常")
    void updateCourse_NotExists_ThrowsException() {
        // Arrange
        Course updateCourse = new Course();
        updateCourse.setId(999);

        when(courseMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.updateById(updateCourse));

        assertEquals("课程不存在", exception.getMessage());
        verify(courseMapper, never()).updateById(any(Course.class));
    }

    // ==================== deleteCourse 测试 ====================

    @Test
    @DisplayName("删除课程 - 成功")
    void deleteCourse_Success() {
        // Arrange
        when(courseMapper.selectById(1)).thenReturn(course);
        when(employeeCourseMapper.countByCourseId(1)).thenReturn(0);
        when(courseMapper.deleteById(1)).thenReturn(1);

        // Act
        courseService.deleteById(1);

        // Assert
        verify(employeeCourseMapper).countByCourseId(1);
        verify(courseMapper).deleteById(1);
    }

    @Test
    @DisplayName("删除课程 - 已有员工选课无法删除")
    void deleteCourse_HasEnrolledEmployees_ThrowsException() {
        // Arrange
        when(courseMapper.selectById(1)).thenReturn(course);
        when(employeeCourseMapper.countByCourseId(1)).thenReturn(5);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.deleteById(1));

        assertEquals("该课程已有员工选课，不能删除", exception.getMessage());
        verify(courseMapper, never()).deleteById(anyInt());
    }

    // ==================== getCourseById 测试 ====================

    @Test
    @DisplayName("根据ID查询课程 - 成功")
    void getCourseById_Success() {
        // Arrange
        when(courseMapper.selectById(1)).thenReturn(course);

        // Act
        Course result = courseService.selectById(1);

        // Assert
        assertNotNull(result);
        assertEquals("Java编程基础", result.getName());
        verify(courseMapper).selectById(1);
    }

    @Test
    @DisplayName("根据ID查询课程 - 课程不存在抛异常")
    void getCourseById_NotExists_ThrowsException() {
        // Arrange
        when(courseMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.selectById(999));

        assertEquals("课程不存在", exception.getMessage());
    }

    // ==================== enrollCourse 测试 ====================

    @Test
    @DisplayName("选课 - 成功")
    void enrollCourse_Success() {
        // Arrange
        when(courseMapper.selectById(1)).thenReturn(course);
        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeCourseMapper.selectByCondition(any(EmployeeCourse.class))).thenReturn(null);
        when(employeeCourseMapper.insert(any(EmployeeCourse.class))).thenReturn(1);
        when(courseMapper.incrementEnrolled(1)).thenReturn(1);

        // Act
        courseService.enrollCourse(1, 1);

        // Assert
        verify(courseMapper).selectById(1);
        verify(employeeCourseMapper).selectByCondition(any(EmployeeCourse.class));
        verify(employeeCourseMapper).insert(any(EmployeeCourse.class));
        verify(courseMapper).incrementEnrolled(1);
    }

    @Test
    @DisplayName("选课 - 课程不存在抛异常")
    void enrollCourse_CourseNotExists_ThrowsException() {
        // Arrange
        when(courseMapper.selectById(999)).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.enrollCourse(1, 999));

        assertEquals("课程不存在", exception.getMessage());
        verify(employeeCourseMapper, never()).insert(any(EmployeeCourse.class));
    }

    @Test
    @DisplayName("选课 - 课程已停用无法报名")
    void enrollCourse_CourseInactive_ThrowsException() {
        // Arrange
        course.setStatus("INACTIVE");
        when(courseMapper.selectById(1)).thenReturn(course);
        when(employeeMapper.selectById(1)).thenReturn(employee);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.enrollCourse(1, 1));

        assertEquals("该课程已停用，无法报名", exception.getMessage());
        verify(employeeCourseMapper, never()).insert(any(EmployeeCourse.class));
    }

    @Test
    @DisplayName("选课 - 已选过该课程抛异常")
    void enrollCourse_AlreadyEnrolled_ThrowsException() {
        // Arrange
        when(courseMapper.selectById(1)).thenReturn(course);
        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeCourseMapper.selectByCondition(any(EmployeeCourse.class))).thenReturn(employeeCourse);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.enrollCourse(1, 1));

        assertEquals("您已选过该课程", exception.getMessage());
        verify(employeeCourseMapper, never()).insert(any(EmployeeCourse.class));
    }

    @Test
    @DisplayName("选课 - 课程名额已满抛异常")
    void enrollCourse_CourseFull_ThrowsException() {
        // Arrange
        course.setEnrolled(30);  // 已报名人数等于容量
        when(courseMapper.selectById(1)).thenReturn(course);
        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeCourseMapper.selectByCondition(any(EmployeeCourse.class))).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.enrollCourse(1, 1));

        assertEquals("该课程名额已满", exception.getMessage());
        verify(employeeCourseMapper, never()).insert(any(EmployeeCourse.class));
    }

    // ==================== dropCourse 测试 ====================

    @Test
    @DisplayName("退课 - 成功")
    void dropCourse_Success() {
        // Arrange
        when(employeeCourseMapper.selectByCondition(any(EmployeeCourse.class))).thenReturn(employeeCourse);
        when(employeeCourseMapper.updateStatus(1, "DROPPED")).thenReturn(1);
        when(courseMapper.decrementEnrolled(1)).thenReturn(1);

        // Act
        courseService.dropCourse(1, 1);

        // Assert
        verify(employeeCourseMapper).selectByCondition(any(EmployeeCourse.class));
        verify(employeeCourseMapper).updateStatus(1, "DROPPED");
        verify(courseMapper).decrementEnrolled(1);
    }

    @Test
    @DisplayName("退课 - 未找到选课记录抛异常")
    void dropCourse_NotEnrolled_ThrowsException() {
        // Arrange
        when(employeeCourseMapper.selectByCondition(any(EmployeeCourse.class))).thenReturn(null);

        // Act & Assert
        CustomException exception = assertThrows(CustomException.class,
            () -> courseService.dropCourse(1, 1));

        assertEquals("未找到选课记录", exception.getMessage());
        verify(employeeCourseMapper, never()).deleteById(anyInt());
    }

    // ==================== getEmployeeCourses 测试 ====================

    @Test
    @DisplayName("查询员工选课记录 - 成功")
    void getEmployeeCourses_Success() {
        // Arrange
        List<EmployeeCourse> courseList = Arrays.asList(employeeCourse);
        when(employeeCourseMapper.selectByEmployeeId(1)).thenReturn(courseList);

        // Act
        List<EmployeeCourse> result = courseService.getEmployeeCourses(1);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(employeeCourseMapper).selectByEmployeeId(1);
    }

    // ==================== getCourseEmployees 测试 ====================

    @Test
    @DisplayName("查询课程选课员工 - 成功")
    void getCourseEmployees_Success() {
        // Arrange
        List<EmployeeCourse> employeeList = Arrays.asList(employeeCourse);
        when(employeeCourseMapper.selectByCourseId(1)).thenReturn(employeeList);

        // Act
        List<EmployeeCourse> result = courseService.getCourseEmployees(1);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(employeeCourseMapper).selectByCourseId(1);
    }

    // ==================== getActiveCourses 测试 ====================

    @Test
    @DisplayName("查询可用课程 - 成功")
    void getActiveCourses_Success() {
        // Arrange
        List<Course> courseList = Arrays.asList(course);
        when(courseMapper.selectActiveCourses()).thenReturn(courseList);

        // Act
        List<Course> result = courseService.getActiveCourses();

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        verify(courseMapper).selectActiveCourses();
    }

    // ==================== getCourseEnrollmentStats 测试 ====================

    @Test
    @DisplayName("统计课程报名情况 - 有容量限制")
    void getCourseEnrollmentStats_WithCapacity_Success() {
        // Arrange
        when(courseMapper.selectById(1)).thenReturn(course);

        // Act
        Map<String, Object> stats = courseService.getCourseEnrollmentStats(1);

        // Assert
        assertNotNull(stats);
        assertEquals(1, stats.get("courseId"));
        assertEquals("Java编程基础", stats.get("courseName"));
        assertEquals(10, stats.get("enrolled"));
        assertEquals(30, stats.get("capacity"));
        assertEquals(20, stats.get("remaining"));
        assertTrue(stats.get("enrollmentRate").toString().contains("33.33"));
        verify(courseMapper).selectById(1);
    }

    @Test
    @DisplayName("统计课程报名情况 - 无容量限制")
    void getCourseEnrollmentStats_WithoutCapacity_Success() {
        // Arrange
        course.setCapacity(null);
        when(courseMapper.selectById(1)).thenReturn(course);

        // Act
        Map<String, Object> stats = courseService.getCourseEnrollmentStats(1);

        // Assert
        assertNotNull(stats);
        assertEquals(10, stats.get("enrolled"));
        assertNull(stats.get("capacity"));
        assertNull(stats.get("remaining"));
        assertEquals("无限制", stats.get("enrollmentRate"));
    }

    // ==================== getEmployeeEnrollmentStats 测试 ====================

    @Test
    @DisplayName("统计员工选课情况 - 成功")
    void getEmployeeEnrollmentStats_Success() {
        // Arrange
        List<EmployeeCourse> completedCourses = Arrays.asList(employeeCourse);
        when(employeeCourseMapper.countByEmployeeId(1)).thenReturn(5);
        when(employeeCourseMapper.selectCompletedByEmployeeId(1)).thenReturn(completedCourses);

        // Act
        Map<String, Object> stats = courseService.getEmployeeEnrollmentStats(1);

        // Assert
        assertNotNull(stats);
        assertEquals(1, stats.get("employeeId"));
        assertEquals(5, stats.get("totalCourses"));
        assertEquals(1, stats.get("completedCourses"));
        assertEquals(4, stats.get("inProgressCourses"));
    }

    // ==================== countActiveCourses 测试 ====================

    @Test
    @DisplayName("统计活跃课程总数 - 成功")
    void countActiveCourses_Success() {
        // Arrange
        when(courseMapper.countActiveCourses()).thenReturn(10);

        // Act
        int result = courseService.countActiveCourses();

        // Assert
        assertEquals(10, result);
        verify(courseMapper).countActiveCourses();
    }
    
    // ==================== recordGrade 测试 ====================
    
    @Test
    @DisplayName("录入成绩 - 成功")
    void recordGrade_Success() {
        // Arrange
        employeeCourse.setStatus("ENROLLED");
        when(employeeCourseMapper.selectById(1)).thenReturn(employeeCourse);
        when(employeeCourseMapper.updateScore(anyInt(), any())).thenReturn(1);
        when(employeeCourseMapper.updateStatus(anyInt(), eq("COMPLETED"))).thenReturn(1);
        
        // Act
        assertDoesNotThrow(() -> courseService.recordGrade(1, 85.5));
        
        // Assert
        verify(employeeCourseMapper).selectById(1);
        verify(employeeCourseMapper).updateScore(eq(1), any());
        verify(employeeCourseMapper).updateStatus(1, "COMPLETED");
    }
    
    @Test
    @DisplayName("录入成绩 - 选课记录不存在")
    void recordGrade_RecordNotFound() {
        // Arrange
        when(employeeCourseMapper.selectById(1)).thenReturn(null);
        
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class, 
            () -> courseService.recordGrade(1, 85.5));
        assertEquals("选课记录不存在", exception.getMessage());
        
        verify(employeeCourseMapper).selectById(1);
        verify(employeeCourseMapper, never()).updateScore(anyInt(), any());
    }
    
    @Test
    @DisplayName("录入成绩 - 分数小于0")
    void recordGrade_ScoreLessThanZero() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class, 
            () -> courseService.recordGrade(1, -10.0));
        assertEquals("成绩必须在0-100之间", exception.getMessage());
        
        verify(employeeCourseMapper, never()).selectById(anyInt());
    }
    
    @Test
    @DisplayName("录入成绩 - 分数大于100")
    void recordGrade_ScoreGreaterThan100() {
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class, 
            () -> courseService.recordGrade(1, 150.0));
        assertEquals("成绩必须在0-100之间", exception.getMessage());
        
        verify(employeeCourseMapper, never()).selectById(anyInt());
    }
    
    @Test
    @DisplayName("录入成绩 - 状态不是ENROLLED")
    void recordGrade_InvalidStatus() {
        // Arrange
        employeeCourse.setStatus("COMPLETED");
        when(employeeCourseMapper.selectById(1)).thenReturn(employeeCourse);
        
        // Act & Assert
        CustomException exception = assertThrows(CustomException.class, 
            () -> courseService.recordGrade(1, 85.5));
        assertEquals("只能给已报名状态的选课记录录入成绩", exception.getMessage());
        
        verify(employeeCourseMapper).selectById(1);
        verify(employeeCourseMapper, never()).updateScore(anyInt(), any());
    }
    
    @Test
    @DisplayName("录入成绩 - 边界值测试(0分)")
    void recordGrade_BoundaryValueZero() {
        // Arrange
        employeeCourse.setStatus("ENROLLED");
        when(employeeCourseMapper.selectById(1)).thenReturn(employeeCourse);
        when(employeeCourseMapper.updateScore(anyInt(), any())).thenReturn(1);
        when(employeeCourseMapper.updateStatus(anyInt(), eq("COMPLETED"))).thenReturn(1);
        
        // Act
        assertDoesNotThrow(() -> courseService.recordGrade(1, 0.0));
        
        // Assert
        verify(employeeCourseMapper).updateScore(eq(1), any());
    }
    
    @Test
    @DisplayName("录入成绩 - 边界值测试(100分)")
    void recordGrade_BoundaryValue100() {
        // Arrange
        employeeCourse.setStatus("ENROLLED");
        when(employeeCourseMapper.selectById(1)).thenReturn(employeeCourse);
        when(employeeCourseMapper.updateScore(anyInt(), any())).thenReturn(1);
        when(employeeCourseMapper.updateStatus(anyInt(), eq("COMPLETED"))).thenReturn(1);
        
        // Act
        assertDoesNotThrow(() -> courseService.recordGrade(1, 100.0));
        
        // Assert
        verify(employeeCourseMapper).updateScore(eq(1), any());
    }
}
