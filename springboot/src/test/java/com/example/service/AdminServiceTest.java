package com.example.service;

import com.example.entity.Account;
import com.example.entity.Admin;
import com.example.exception.CustomException;
import com.example.mapper.AdminMapper;
import com.example.utils.PasswordUtil;
import com.example.utils.SecurityVerifyUtil;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * AdminService 单元测试
 * 测试管理员登录、增删改查、密码重置等核心功能
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("管理员服务测试")
class AdminServiceTest {

    @Mock
    private AdminMapper adminMapper;
    
    @Mock
    private SecurityVerifyUtil securityVerifyUtil;

    @InjectMocks
    private AdminService adminService;

    private Admin admin;
    private Admin superAdmin;

    @BeforeAll
    static void initPasswordEncoder() throws Exception {
        java.lang.reflect.Field field = PasswordUtil.class.getDeclaredField("passwordEncoder");
        field.setAccessible(true);
        field.set(null, new BCryptPasswordEncoder());
    }

    @BeforeEach
    void setUp() {
        // 普通管理员
        admin = new Admin();
        admin.setId(1);
        admin.setUsername("admin");
        admin.setPassword(PasswordUtil.encode("123456"));
        admin.setName("管理员");
        admin.setRole("管理员");
        admin.setStatus("ACTIVE");
        admin.setIsSuper(0);

        // 超级管理员
        superAdmin = new Admin();
        superAdmin.setId(2);
        superAdmin.setUsername("superadmin");
        superAdmin.setPassword(PasswordUtil.encode("123456"));
        superAdmin.setName("超级管理员");
        superAdmin.setRole("超级管理员");
        superAdmin.setStatus("ACTIVE");
        superAdmin.setIsSuper(1);
    }

    /**
     * 测试管理员登录成功
     */
    @Test
    @DisplayName("登录成功")
    void testLoginSuccess() {
        Account account = new Account();
        account.setUsername("admin");
        account.setPassword("123456");

        when(adminMapper.selectByUsername("admin")).thenReturn(admin);

        Account result = adminService.login(account);

        assertNotNull(result);
        assertEquals("admin", result.getUsername());
        assertEquals("管理员", result.getName());
        verify(adminMapper, times(1)).selectByUsername("admin");
    }

    /**
     * 测试管理员登录失败 - 用户不存在
     */
    @Test
    @DisplayName("登录失败-用户不存在")
    void testLoginUserNotFound() {
        Account account = new Account();
        account.setUsername("nonexist");
        account.setPassword("123456");

        when(adminMapper.selectByUsername("nonexist")).thenReturn(null);

        assertThrows(CustomException.class, () -> adminService.login(account));
    }

    /**
     * 测试管理员登录失败 - 密码错误
     */
    @Test
    @DisplayName("登录失败-密码错误")
    void testLoginWrongPassword() {
        Account account = new Account();
        account.setUsername("admin");
        account.setPassword("wrongpassword");

        when(adminMapper.selectByUsername("admin")).thenReturn(admin);

        assertThrows(CustomException.class, () -> adminService.login(account));
    }

    /**
     * 测试添加管理员成功
     */
    @Test
    @DisplayName("添加管理员成功")
    void testAddAdminSuccess() {
        Admin newAdmin = new Admin();
        newAdmin.setUsername("newadmin");
        newAdmin.setPassword("123456");
        newAdmin.setName("新管理员");

        when(adminMapper.checkUsernameExists("newadmin")).thenReturn(0);
        when(adminMapper.insert(any(Admin.class))).thenReturn(1);

        assertDoesNotThrow(() -> adminService.add(newAdmin));
        verify(adminMapper, times(1)).insert(any(Admin.class));
    }

    /**
     * 测试添加管理员失败 - 用户名已存在
     */
    @Test
    @DisplayName("添加管理员失败-用户名已存在")
    void testAddAdminDuplicateUsername() {
        Admin newAdmin = new Admin();
        newAdmin.setUsername("admin");
        newAdmin.setPassword("123456");
        newAdmin.setName("新管理员");

        when(adminMapper.checkUsernameExists("admin")).thenReturn(1);

        assertThrows(CustomException.class, () -> adminService.add(newAdmin));
        verify(adminMapper, never()).insert(any(Admin.class));
    }

    /**
     * 测试删除普通管理员成功
     */
    @Test
    @DisplayName("删除普通管理员成功")
    void testDeleteAdminSuccess() {
        when(adminMapper.selectById(2)).thenReturn(superAdmin); // operator
        when(adminMapper.selectById(1)).thenReturn(admin);      // target (regular)
        when(adminMapper.deleteById(1)).thenReturn(1);

        assertDoesNotThrow(() -> adminService.deleteById(1, 2, null));
        verify(adminMapper, times(1)).deleteById(1);
    }

    /**
     * 测试删除失败 - 不能删除最后一个活跃超管
     */
    @Test
    @DisplayName("删除失败-不能删除最后一个活跃超管")
    void testDeleteLastSuperAdmin() {
        Admin anotherSuper = new Admin();
        anotherSuper.setId(3);
        anotherSuper.setIsSuper(1);
        anotherSuper.setStatus("ACTIVE");

        when(adminMapper.selectById(2)).thenReturn(superAdmin);    // operator
        when(adminMapper.selectById(3)).thenReturn(anotherSuper);  // target (super)
        doNothing().when(securityVerifyUtil).performSecondVerify(any(), any(), anyString());
        when(adminMapper.countActiveSuperAdmins()).thenReturn(1);

        assertThrows(CustomException.class, () -> adminService.deleteById(3, 2, "123456"));
        verify(adminMapper, never()).deleteById(3);
    }

    /**
     * 测试删除失败 - 不能删除自己
     */
    @Test
    @DisplayName("删除失败-不能删除自己")
    void testDeleteSelf() {
        assertThrows(CustomException.class, () -> adminService.deleteById(2, 2, null));
        verify(adminMapper, never()).deleteById(anyInt());
    }

    /**
     * 测试删除超管 - 二次验证失败
     */
    @Test
    @DisplayName("删除超管-二次验证失败")
    void testDeleteSuperAdmin_VerificationFailed() {
        Admin anotherSuper = new Admin();
        anotherSuper.setId(3);
        anotherSuper.setIsSuper(1);
        anotherSuper.setStatus("ACTIVE");

        when(adminMapper.selectById(2)).thenReturn(superAdmin);
        when(adminMapper.selectById(3)).thenReturn(anotherSuper);
        doThrow(new CustomException("密码错误，操作取消"))
            .when(securityVerifyUtil).performSecondVerify(any(), any(), anyString());

        assertThrows(CustomException.class, () -> adminService.deleteById(3, 2, "wrong"));
        verify(adminMapper, never()).deleteById(anyInt());
    }

    /**
     * 测试更新普通管理员信息 - 无需二次验证
     */
    @Test
    @DisplayName("更新普通管理员信息-无需二次验证")
    void testUpdateAdmin() {
        Admin updateAdmin = new Admin();
        updateAdmin.setId(1);
        updateAdmin.setName("更新后的名字");

        when(adminMapper.selectById(2)).thenReturn(superAdmin); // operator
        when(adminMapper.selectById(1)).thenReturn(admin);      // target
        when(adminMapper.updateById(any(Admin.class))).thenReturn(1);

        assertDoesNotThrow(() -> adminService.updateById(updateAdmin, 2, null));
        verify(securityVerifyUtil, never()).performSecondVerify(any(), any(), any());
        verify(adminMapper, times(1)).updateById(any(Admin.class));
    }

    /**
     * 测试更新超管信息 - 需要二次验证且通过
     */
    @Test
    @DisplayName("更新超管信息-需要二次验证且通过")
    void testUpdateAdmin_SuperAdmin_VerifySuccess() {
        Admin anotherSuper = new Admin();
        anotherSuper.setId(3);
        anotherSuper.setIsSuper(1);
        anotherSuper.setStatus("ACTIVE");

        Admin updateAdmin = new Admin();
        updateAdmin.setId(3);
        updateAdmin.setName("更新后的超管名字");

        when(adminMapper.selectById(2)).thenReturn(superAdmin);
        when(adminMapper.selectById(3)).thenReturn(anotherSuper);
        doNothing().when(securityVerifyUtil).performSecondVerify(any(), any(), any());
        when(adminMapper.updateById(any(Admin.class))).thenReturn(1);

        assertDoesNotThrow(() -> adminService.updateById(updateAdmin, 2, "123456"));
        verify(securityVerifyUtil).performSecondVerify(any(), any(), eq("123456"));
        verify(adminMapper, times(1)).updateById(any(Admin.class));
    }

    /**
     * 测试更新超管信息 - 密码验证失败
     */
    @Test
    @DisplayName("更新超管信息-密码验证失败")
    void testUpdateAdmin_SuperAdmin_VerifyFailed() {
        Admin anotherSuper = new Admin();
        anotherSuper.setId(3);
        anotherSuper.setIsSuper(1);

        Admin updateAdmin = new Admin();
        updateAdmin.setId(3);
        updateAdmin.setName("尝试修改");

        when(adminMapper.selectById(2)).thenReturn(superAdmin);
        when(adminMapper.selectById(3)).thenReturn(anotherSuper);
        doThrow(new CustomException("密码错误，操作取消"))
            .when(securityVerifyUtil).performSecondVerify(any(), any(), anyString());

        assertThrows(CustomException.class, () -> adminService.updateById(updateAdmin, 2, "wrong"));
        verify(adminMapper, never()).updateById(any(Admin.class));
    }

    /**
     * 测试重置普通管理员密码 - 无需二次验证
     */
    @Test
    @DisplayName("重置普通管理员密码-无需二次验证")
    void testResetPassword() {
        when(adminMapper.selectById(2)).thenReturn(superAdmin); // operator
        when(adminMapper.selectById(1)).thenReturn(admin);      // target
        when(adminMapper.updatePassword(anyInt(), anyString())).thenReturn(1);

        assertDoesNotThrow(() -> adminService.resetPassword(1, 2, null));
        verify(adminMapper, times(1)).updatePassword(eq(1), anyString());
    }

    /**
     * 测试重置超管密码 - 需要二次验证且通过
     */
    @Test
    @DisplayName("重置超管密码-需要二次验证且通过")
    void testResetPassword_SuperAdmin_VerifySuccess() {
        Admin anotherSuper = new Admin();
        anotherSuper.setId(3);
        anotherSuper.setIsSuper(1);

        when(adminMapper.selectById(2)).thenReturn(superAdmin);
        when(adminMapper.selectById(3)).thenReturn(anotherSuper);
        doNothing().when(securityVerifyUtil).performSecondVerify(any(), any(), any());
        when(adminMapper.updatePassword(anyInt(), anyString())).thenReturn(1);

        assertDoesNotThrow(() -> adminService.resetPassword(3, 2, "123456"));
        verify(securityVerifyUtil).performSecondVerify(any(), any(), eq("123456"));
        verify(adminMapper, times(1)).updatePassword(eq(3), anyString());
    }

    /**
     * 测试重置自己的密码 - 应该抛出异常
     */
    @Test
    @DisplayName("重置自己的密码-抛出异常")
    void testResetPassword_Self() {
        assertThrows(CustomException.class, () -> adminService.resetPassword(2, 2, "123456"));
        verify(adminMapper, never()).updatePassword(anyInt(), anyString());
    }

    /**
     * 测试分页查询
     */
    @Test
    @DisplayName("分页查询管理员")
    void testSelectPage() {
        List<Admin> adminList = Arrays.asList(admin, superAdmin);
        when(adminMapper.selectAllAdmins(isNull(), isNull(), isNull(), isNull())).thenReturn(adminList);

        PageInfo<Admin> pageInfo = adminService.selectPage(1, 10, new Admin());

        assertNotNull(pageInfo);
        verify(adminMapper, times(1)).selectAllAdmins(isNull(), isNull(), isNull(), isNull());
    }

    /**
     * 测试根据ID查询
     */
    @Test
    @DisplayName("根据ID查询管理员")
    void testSelectById() {
        when(adminMapper.selectById(1)).thenReturn(admin);

        Admin result = adminService.selectById(1);

        assertNotNull(result);
        assertEquals("admin", result.getUsername());
        verify(adminMapper, times(1)).selectById(1);
    }

    // ==================== 根据ID查询 ====================

    /**
     * 测试根据ID查询
     */
    @Test
    @DisplayName("根据ID查询管理员")
    void testSelectById_WithinSelectAll() {
        // No selectAll method - just verify selectById separately
    }
}
