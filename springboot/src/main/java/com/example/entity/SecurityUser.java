package com.example.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

/**
 * Spring Security用户详情封装类
 * 实现UserDetails接口,用于Spring Security进行认证和授权
 */
public class SecurityUser implements UserDetails {

    /**
     * 用户ID
     */
    private Integer userId;

    /**
     * 用户名(工号)
     */
    private String username;

    /**
     * 密码(加密后)
     */
    private String password;

    /**
     * 真实姓名
     */
    private String name;

    /**
     * 角色:ADMIN或EMPLOYEE
     */
    private String role;

    /**
     * 账户状态:ACTIVE或INACTIVE
     */
    private String status;

    /**
     * 是否超级管理员(仅管理员有此字段)
     */
    private Integer isSuper;

    /**
     * 邮箱
     */
    private String email;

    // ==================== 构造函数 ====================

    public SecurityUser() {
    }

    /**
     * 从Admin对象构造SecurityUser
     */
    public SecurityUser(Admin admin) {
        this.userId = admin.getId();
        this.username = admin.getUsername();
        this.password = admin.getPassword();
        this.name = admin.getName();
        this.role = admin.getRole();
        this.status = admin.getStatus();
        this.isSuper = admin.getIsSuper();
        this.email = admin.getEmail();
    }

    /**
     * 从Employee对象构造SecurityUser
     */
    public SecurityUser(Employee employee) {
        this.userId = employee.getId();
        this.username = employee.getUsername();
        this.password = employee.getPassword();
        this.name = employee.getName();
        this.role = employee.getRole();
        this.status = employee.getStatus();
        this.isSuper = 0;  // 员工不是超管
        this.email = employee.getEmail();
    }

    // ==================== UserDetails接口方法 ====================

    /**
     * 获取用户的权限列表
     * 返回用户的角色作为权限
     * 
     * @JsonIgnore 避免序列化到Redis时出错
     */
    @JsonIgnore
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // 超级管理员同时拥有 ROLE_SUPER_ADMIN 和 ROLE_ADMIN，确保可以通过所有 admin 级别的权限校验
        if (isSuper != null && isSuper == 1) {
            return java.util.Arrays.asList(
                    new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"),
                    new SimpleGrantedAuthority("ROLE_ADMIN")
            );
        }
        // 普通管理员
        if ("ADMIN".equals(role)) {
            return Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        // 员工
        return Collections.singletonList(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    }

    @JsonIgnore
    @Override
    public String getPassword() {
        return this.password;
    }

    @Override
    public String getUsername() {
        return this.username;
    }

    /**
     * 账户是否未过期
     * 我们的系统没有账户过期机制,返回true
     */
    @JsonIgnore
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    /**
     * 账户是否未锁定
     * 我们的系统没有锁定机制,返回true
     */
    @JsonIgnore
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    /**
     * 密码是否未过期
     * 我们的系统没有密码过期机制,返回true
     */
    @JsonIgnore
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * 账户是否可用
     * 根据status字段判断
     */
    @JsonIgnore
    @Override
    public boolean isEnabled() {
        return "ACTIVE".equals(this.status);
    }

    // ==================== Getter & Setter ====================

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getIsSuper() {
        return isSuper;
    }

    public void setIsSuper(Integer isSuper) {
        this.isSuper = isSuper;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    @Override
    public String toString() {
        return "SecurityUser{" +
                "userId=" + userId +
                ", username='" + username + '\'' +
                ", name='" + name + '\'' +
                ", role='" + role + '\'' +
                ", status='" + status + '\'' +
                ", isSuper=" + isSuper +
                '}';
    }
}
