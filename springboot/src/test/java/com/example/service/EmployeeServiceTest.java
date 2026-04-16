package com.example.service;

import com.example.entity.Employee;
import com.example.exception.CustomException;
import com.example.mapper.EmployeeMapper;
import com.example.utils.PasswordUtil;
import com.github.pagehelper.PageInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * EmployeeService 单元测试
 * 测试员工管理的核心功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("员工服务测试")
class EmployeeServiceTest {

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private EmployeeService employeeService;

    private Employee employee;

    @BeforeAll
    static void initPasswordEncoder() throws Exception {
        java.lang.reflect.Field field = PasswordUtil.class.getDeclaredField("passwordEncoder");
        field.setAccessible(true);
        field.set(null, new BCryptPasswordEncoder());
    }

    @BeforeEach
    void setUp() {
        employee = new Employee();
        employee.setId(1);
        employee.setUsername("emp001");
        employee.setPassword(PasswordUtil.encode("123456"));
        employee.setName("张三");
        employee.setPhone("13800138000");
        employee.setEmail("zhangsan@bank.com");
        employee.setDepartment("技术部");
        employee.setPosition("工程师");
        employee.setStatus("在职");
    }

    /**
     * 测试添加员工成功
     */
    @Test
    @DisplayName("添加员工成功")
    void testAddEmployeeSuccess() {
        Employee newEmployee = new Employee();
        newEmployee.setUsername("emp002");
        newEmployee.setPassword("123456");
        newEmployee.setName("李四");
        newEmployee.setDepartment("技术部");

        when(employeeMapper.selectByUsername("emp002")).thenReturn(null);
        when(employeeMapper.insert(any(Employee.class))).thenReturn(1);

        assertDoesNotThrow(() -> employeeService.add(newEmployee));
        verify(employeeMapper, times(1)).insert(any(Employee.class));
    }

    /**
     * 测试添加员工失败 - 用户名已存在
     */
    @Test
    @DisplayName("添加员工失败-用户名已存在")
    void testAddEmployeeDuplicateUsername() {
        Employee newEmployee = new Employee();
        newEmployee.setUsername("emp001");
            when(employeeMapper.selectByUsername("emp001")).thenReturn(employee);

        newEmployee.setPassword("123456");
    newEmployee.setName("李四");

        assertThrows(CustomException.class, () -> employeeService.add(newEmployee));
        verify(employeeMapper, never()).insert(any(Employee.class));
    }

    /**
     * 测试添加员工失败 - 密码过短
     */
    @Test
    @DisplayName("添加员工失败-密码过短")
    void testAddEmployeePasswordTooShort() {
        Employee newEmployee = new Employee();
        newEmployee.setUsername("emp003");
        newEmployee.setPassword("123");

        assertThrows(CustomException.class, () -> employeeService.add(newEmployee));
        verify(employeeMapper, never()).insert(any(Employee.class));
    }

    /**
     * 测试删除员工
     */
    @Test
    @DisplayName("删除员工")
    void testDeleteEmployee() {
        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeMapper.deleteById(1)).thenReturn(1);

        assertDoesNotThrow(() -> employeeService.deleteById(1));
        verify(employeeMapper, times(1)).deleteById(1);
    }

    /**
     * 测试更新员工信息
     */
    @Test
    @DisplayName("更新员工信息")
    void testUpdateEmployee() {
        Employee updateEmployee = new Employee();
        updateEmployee.setId(1);
        updateEmployee.setName("张三更新");
        updateEmployee.setDepartment("市场部");

        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeMapper.updateById(any(Employee.class))).thenReturn(1);

        assertDoesNotThrow(() -> employeeService.updateById(updateEmployee));
        verify(employeeMapper, times(1)).updateById(any(Employee.class));
    }

    /**
     * 测试更新员工密码
     */
    @Test
    @DisplayName("更新员工密码")
    void testUpdateEmployeePassword() {
        Employee updateEmployee = new Employee();
        updateEmployee.setId(1);
        updateEmployee.setPassword("newpassword");

        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeMapper.updateById(any(Employee.class))).thenReturn(1);

        assertDoesNotThrow(() -> employeeService.updateById(updateEmployee));
        verify(employeeMapper, times(1)).updateById(any(Employee.class));
    }

    /**
     * 测试重置密码
     */
    @Test
    @DisplayName("重置员工密码")
    void testResetPassword() {
        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeMapper.updatePassword(any(Employee.class))).thenReturn(1);

        assertDoesNotThrow(() -> employeeService.resetPassword(1, "newpassword"));
        verify(employeeMapper, times(1)).updatePassword(any(Employee.class));
    }

    /**
     * 测试更新员工状态
     */
    @Test
    @DisplayName("更新员工状态")
    void testUpdateStatus() {
        when(employeeMapper.selectById(1)).thenReturn(employee);
        when(employeeMapper.updateStatus(1, "INACTIVE")).thenReturn(1);

        assertDoesNotThrow(() -> employeeService.updateStatus(1, "INACTIVE"));
        verify(employeeMapper, times(1)).updateStatus(1, "INACTIVE");
    }

    /**
     * 测试更新状态失败 - 无效状态
     */
    @Test
    @DisplayName("更新状态失败-无效状态")
    void testUpdateStatusInvalid() {
        assertThrows(CustomException.class, () -> employeeService.updateStatus(1, "无效状态"));
        verify(employeeMapper, never()).updateById(any(Employee.class));
    }

    /**
     * 测试分页查询
     */
    @Test
    @DisplayName("分页查询员工")
    void testSelectPage() {
        List<Employee> employeeList = Arrays.asList(employee);
        when(employeeMapper.selectAll(any(Employee.class))).thenReturn(employeeList);

        PageInfo<Employee> pageInfo = employeeService.selectPage(1, 10, new Employee());

        assertNotNull(pageInfo);
        assertEquals(1, pageInfo.getList().size());
        verify(employeeMapper, times(1)).selectAll(any(Employee.class));
    }

    /**
     * 测试根据ID查询
     */
    @Test
    @DisplayName("根据ID查询员工")
    void testSelectById() {
        when(employeeMapper.selectById(1)).thenReturn(employee);

        Employee result = employeeService.selectById(1);

        assertNotNull(result);
        assertEquals("emp001", result.getUsername());
        verify(employeeMapper, times(1)).selectById(1);
    }

    /**
     * 测试按部门统计
     */
    @Test
    @DisplayName("按部门统计员工")
    void testCountByDepartment() {
        String department = "技术部";
        
        when(employeeMapper.countByDepartment(department)).thenReturn(10);

        int result = employeeService.countByDepartment(department);

        assertEquals(10, result);
        verify(employeeMapper, times(1)).countByDepartment(department);
    }

    /**
     * 测试按职位统计
     */
    @Test
    @DisplayName("按职位统计员工")
    void testCountByPosition() {
        String position = "工程师";
        
        when(employeeMapper.countByPosition(position)).thenReturn(15);

        int result = employeeService.countByPosition(position);

        assertEquals(15, result);
        verify(employeeMapper, times(1)).countByPosition(position);
    }

    /**
     * 测试查询所有员工
     */
    @Test
    @DisplayName("查询所有员工")
    void testSelectAll() {
        List<Employee> employeeList = Arrays.asList(employee);
        when(employeeMapper.selectAll(any(Employee.class))).thenReturn(employeeList);

        List<Employee> result = employeeService.selectAll(new Employee());

        assertNotNull(result);
        assertEquals(1, result.size());
        verify(employeeMapper, times(1)).selectAll(any(Employee.class));
    }
}
