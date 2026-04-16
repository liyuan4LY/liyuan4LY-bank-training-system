package com.example.service;

import com.example.entity.Admin;
import com.example.entity.Employee;
import com.example.entity.SecurityUser;
import com.example.mapper.AdminMapper;
import com.example.mapper.EmployeeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Spring Security用户详情服务实现类
 * 
 * 功能:根据用户名加载用户信息,供Spring Security进行认证
 * 
 * 注意:username的格式为 "工号:角色",例如 "admin:ADMIN" 或 "E001:EMPLOYEE"
 * 这样可以区分管理员表和员工表
 */
@Service("userDetailsService")
public class UserDetailsServiceImpl implements UserDetailsService {

    private static final Logger logger = LoggerFactory.getLogger(UserDetailsServiceImpl.class);

    @Autowired
    private AdminMapper adminMapper;

    @Autowired
    private EmployeeMapper employeeMapper;

    /**
     * 根据用户名加载用户详情
     * 
     * @param usernameWithRole 格式: "username:role" 例如 "admin:ADMIN"
     * @return UserDetails 用户详情对象
     * @throws UsernameNotFoundException 用户不存在时抛出
     */
    @Override
    public UserDetails loadUserByUsername(String usernameWithRole) throws UsernameNotFoundException {
        logger.info("UserDetailsService正在加载用户: {}", usernameWithRole);

        // 解析username和role
        String[] parts = usernameWithRole.split(":");
        if (parts.length != 2) {
            logger.error("用户名格式错误: {}", usernameWithRole);
            throw new UsernameNotFoundException("用户名格式错误");
        }

        String username = parts[0];
        String role = parts[1];

        logger.info("解析结果 - username: {}, role: {}", username, role);

        // 根据角色查询不同的表
        if ("ADMIN".equals(role)) {
            return loadAdmin(username);
        } else if ("EMPLOYEE".equals(role)) {
            return loadEmployee(username);
        } else {
            logger.error("未知的角色类型: {}", role);
            throw new UsernameNotFoundException("未知的角色类型: " + role);
        }
    }

    /**
     * 加载管理员用户
     */
    private UserDetails loadAdmin(String username) {
        Admin admin = adminMapper.selectByUsername(username);
        if (admin == null) {
            logger.error("管理员不存在: {}", username);
            throw new UsernameNotFoundException("管理员不存在: " + username);
        }

        logger.info("成功加载管理员: {}", admin);
        return new SecurityUser(admin);
    }

    /**
     * 加载员工用户
     */
    private UserDetails loadEmployee(String username) {
        Employee employee = employeeMapper.selectByUsername(username);
        if (employee == null) {
            logger.error("员工不存在: {}", username);
            throw new UsernameNotFoundException("员工不存在: " + username);
        }

        logger.info("成功加载员工: {}", employee);
        return new SecurityUser(employee);
    }
}
