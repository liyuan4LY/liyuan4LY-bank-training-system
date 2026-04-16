package com.example.utils;

import com.example.entity.Admin;
import com.example.exception.CustomException;
import com.example.mapper.AdminMapper;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 安全验证工具类
 * Security Verification Utility
 * 
 * 功能说明：
 * 1. 当前用户密码验证（二次验证）
 * 2. 判断操作是否需要二次验证
 * 3. 获取当前登录用户信息
 * 
 * 注意：由于项目未启用Spring Security，此类提供简化的验证功能
 */
@Component
public class SecurityVerifyUtil {

    @Resource
    private AdminMapper adminMapper;

    /**
     * 验证管理员密码（使用PasswordUtil加密验证）
     * 
     * @param adminId 管理员ID
     * @param password 输入的密码（明文）
     * @throws CustomException 密码错误时抛出异常
     */
    public void verifyAdminPassword(Integer adminId, String password) {
        if (adminId == null) {
            throw new CustomException("管理员ID不能为空");
        }
        if (password == null || password.trim().isEmpty()) {
            throw new CustomException("请输入密码进行二次验证");
        }

        // 从数据库获取管理员信息
        Admin admin = adminMapper.selectById(adminId);
        if (admin == null) {
            throw new CustomException("管理员不存在");
        }

        // 使用PasswordUtil进行加密密码对比
        if (!PasswordUtil.matches(password, admin.getPassword())) {
            throw new CustomException("密码验证失败，操作取消");
        }
    }
    
    /**
     * 检查是否需要二次验证（基于两个Admin对象）
     * 规则：操作者是超管 且 目标也是超管 → 需要二次验证
     * 
     * @param operator 操作者
     * @param target 目标管理员
     * @return true-需要验证，false-不需要验证
     */
    public boolean needSecondVerify(Admin operator, Admin target) {
        if (operator == null || target == null) {
            return false;
        }
        
        // 操作者是超管 且 目标也是超管
        return operator.getIsSuper() != null && operator.getIsSuper() == 1
                && target.getIsSuper() != null && target.getIsSuper() == 1;
    }
    
    /**
     * 执行二次验证
     * 如果需要二次验证但密码错误，抛出异常
     * 
     * @param operator 操作者
     * @param target 目标管理员
     * @param verifyPassword 验证密码
     */
    public void performSecondVerify(Admin operator, Admin target, String verifyPassword) {
        if (needSecondVerify(operator, target)) {
            if (verifyPassword == null || verifyPassword.trim().isEmpty()) {
                throw new CustomException("此操作需要输入您的密码进行验证");
            }
            
            if (!PasswordUtil.matches(verifyPassword, operator.getPassword())) {
                throw new CustomException("密码错误，操作取消");
            }
        }
    }

    /**
     * 判断操作是否需要二次验证
     * 规则：超级管理员操作普通管理员不需要验证，操作超级管理员需要验证
     * 
     * @param targetAdminId 目标管理员ID
     * @return true-需要验证，false-不需要验证
     */
    public boolean needSecondVerify(Integer targetAdminId) {
        if (targetAdminId == null) {
            return false;
        }

        // 获取目标管理员信息
        Admin targetAdmin = adminMapper.selectById(targetAdminId);
        if (targetAdmin == null) {
            throw new CustomException("目标管理员不存在");
        }

        // 判断目标是否为超级管理员
        return targetAdmin.getIsSuper() != null && targetAdmin.getIsSuper() == 1;
    }

    /**
     * 检查管理员是否为超级管理员
     * @param adminId 管理员ID
     * @return true-是超级管理员，false-不是
     */
    public boolean isSuperAdmin(Integer adminId) {
        if (adminId == null) {
            return false;
        }
        Admin admin = adminMapper.selectById(adminId);
        return admin != null && admin.getIsSuper() != null && admin.getIsSuper() == 1;
    }

    /**
     * 确保管理员是超级管理员
     * @param adminId 管理员ID
     * @throws CustomException 不是超级管理员时抛出异常
     */
    public void ensureSuperAdmin(Integer adminId) {
        if (!isSuperAdmin(adminId)) {
            throw new CustomException("权限不足，仅超级管理员可执行此操作");
        }
    }
}
