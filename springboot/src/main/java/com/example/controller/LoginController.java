package com.example.controller;

import com.example.entity.Account;
import com.example.entity.Admin;
import com.example.entity.Employee;
import com.example.entity.SecurityUser;
import com.example.exception.CustomException;
import com.example.mapper.AdminMapper;
import com.example.mapper.EmployeeMapper;
import com.example.service.AdminService;
import com.example.service.EmailService;
import com.example.service.EmployeeService;
import com.example.service.SmsService;
import com.example.utils.JwtUtil;
import com.example.utils.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 登录认证Controller
 * Login & Authentication Controller
 *
 * 功能:
 * 1. 登录(管理员/员工) - 集成Spring Security + JWT
 * 2. 退出登录 - 清除Redis Token
 * 3. 发送短信验证码
 * 4. 重置密码
 */
@Validated
@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private static final Logger logger = LoggerFactory.getLogger(LoginController.class);

    @Resource
    private AdminService adminService;

    @Resource
    private EmployeeService employeeService;

    @Resource
    private EmailService emailService;

    @Resource
    private SmsService smsService;

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private EmployeeMapper employeeMapper;

    @Autowired(required = false)
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 登录接口 - 集成Spring Security + JWT
     * POST /api/auth/login
     *
     * @param account 包含username、password、role
     * @return Token + 用户信息
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Account account) {
        logger.info("登录请求 - username: {}, role: {}", account.getUsername(), account.getRole());

        // 1. 参数验证
        if (account.getUsername() == null || account.getUsername().trim().isEmpty()) {
            return Result.error("工号不能为空");
        }
        if (account.getPassword() == null || account.getPassword().trim().isEmpty()) {
            return Result.error("密码不能为空");
        }
        if (account.getRole() == null || account.getRole().trim().isEmpty()) {
            return Result.error("角色不能为空");
        }

        try {
            // 2. 查询用户(用于返回完整用户信息)
            Account dbAccount;
            if ("ADMIN".equals(account.getRole())) {
                Admin admin = adminMapper.selectByUsername(account.getUsername());
                if (admin == null) {
                    return Result.error("工号或密码错误");
                }
                if ("INACTIVE".equals(admin.getStatus())) {
                    return Result.error("账号已被禁用,请联系管理员");
                }
                dbAccount = admin;
            } else if ("EMPLOYEE".equals(account.getRole())) {
                Employee employee = employeeMapper.selectByUsername(account.getUsername());
                if (employee == null) {
                    return Result.error("工号或密码错误");
                }
                if ("INACTIVE".equals(employee.getStatus())) {
                    return Result.error("账号已被禁用,请联系管理员");
                }
                dbAccount = employee;
            } else {
                return Result.error("角色错误,只能是ADMIN或EMPLOYEE");
            }

            // 3. 使用Spring Security进行认证
            // 注意: UserDetailsService需要的username格式是 "username:role"
            String usernameWithRole = account.getUsername() + ":" + account.getRole();
            UsernamePasswordAuthenticationToken authenticationToken = 
                new UsernamePasswordAuthenticationToken(usernameWithRole, account.getPassword());
            
            Authentication authentication = authenticationManager.authenticate(authenticationToken);
            
            // 4. 认证成功,获取用户详情
            SecurityUser securityUser = (SecurityUser) authentication.getPrincipal();
            logger.info("认证成功: {}", securityUser);

            // 5. 生成JWT Token
            String token = jwtUtil.generateToken(
                securityUser.getUserId(),
                securityUser.getUsername(),
                securityUser.getRole()
            );

            // 6. 将用户信息存入Redis(24小时过期)
            String redisKey = "token:" + securityUser.getRole() + ":" + securityUser.getUserId();
            String userJson = objectMapper.writeValueAsString(securityUser);
            redisTemplate.opsForValue().set(redisKey, userJson, 24, TimeUnit.HOURS);
            
            logger.info("Token已存入Redis,key: {}", redisKey);

            // 7. 构造返回数据
            Map<String, Object> data = new HashMap<>();
            data.put("token", token);
            // 超级管理员: 将 role 设置为 SUPER_ADMIN 以便前端区分
            if (dbAccount instanceof Admin) {
                Admin admin = (Admin) dbAccount;
                if (admin.getIsSuper() != null && admin.getIsSuper() == 1) {
                    admin.setRole("SUPER_ADMIN");
                }
            }
            data.put("user", dbAccount);  // 返回完整用户信息(含所有字段)
            
            logger.info("登录成功 - userId: {}, role: {}", securityUser.getUserId(), securityUser.getRole());
            
            return Result.success("登录成功", data);

        } catch (Exception e) {
            logger.error("登录失败: ", e);
            // 认证失败通常是密码错误
            if (e.getMessage().contains("Bad credentials")) {
                return Result.error("工号或密码错误");
            }
            return Result.error("登录失败: " + e.getMessage());
        }
    }

    /**
     * 退出登录 - 清除Redis中的Token
     * POST /api/auth/logout
     *
     * @return 成功信息
     */
    @PostMapping("/logout")
    public Result<String> logout(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        try {
            // 从Header中提取Token
            String token = null;
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }

            if (token != null) {
                // 从Token中获取用户信息
                Integer userId = jwtUtil.getUserIdFromToken(token);
                String role = jwtUtil.getRoleFromToken(token);

                if (userId != null && role != null) {
                    // 删除Redis中的Token
                    String redisKey = "token:" + role + ":" + userId;
                    redisTemplate.delete(redisKey);
                    logger.info("已清除Redis Token, key: {}", redisKey);
                }
            }

            // 清除SecurityContext
            SecurityContextHolder.clearContext();

            return Result.success("退出成功");
        } catch (Exception e) {
            logger.error("退出登录失败: ", e);
            return Result.success("退出成功");  // 即使出错也返回成功
        }
    }

    /**
     * 发送短信验证码（忘记密码用）
     * POST /api/auth/send-code
     *
     * @param params 包含username和role
     * @return 成功信息
     */
    @PostMapping("/send-code")
    public Result<String> sendVerificationCode(@RequestBody Map<String, String> params) {
        String username = params.get("username");
        String role = params.get("role");

        if (username == null || username.trim().isEmpty()) {
            return Result.error("工号不能为空");
        }
        if (role == null || role.trim().isEmpty()) {
            return Result.error("角色不能为空");
        }

        // 根据角色查询用户手机号
        String phone = null;
        if ("ADMIN".equals(role)) {
            Admin admin = adminMapper.selectByUsername(username);
            if (admin == null) {
                return Result.error("该工号不存在");
            }
            phone = admin.getPhone();
        } else if ("EMPLOYEE".equals(role)) {
            Employee employee = employeeMapper.selectByUsername(username);
            if (employee == null) {
                return Result.error("该工号不存在");
            }
            phone = employee.getPhone();
        } else {
            return Result.error("角色错误");
        }

        if (phone == null || phone.trim().isEmpty()) {
            return Result.error("该账号未绑定手机号,请联系管理员");
        }

        // 发送短信验证码
        smsService.sendVerificationCode(phone);

        return Result.success("验证码已发送到手机: " + SmsService.maskPhone(phone));
    }

    /**
     * 重置密码
     * POST /api/auth/reset-password
     *
     * @param params 包含username、role、code、newPassword
     * @return 成功信息
     */
    @PostMapping("/reset-password")
    public Result<String> resetPassword(@RequestBody Map<String, String> params) {
        String username = params.get("username");
        String role = params.get("role");
        String code = params.get("code");
        String newPassword = params.get("newPassword");

        // 参数验证
        if (username == null || username.trim().isEmpty()) {
            return Result.error("工号不能为空");
        }
        if (role == null || role.trim().isEmpty()) {
            return Result.error("角色不能为空");
        }
        if (code == null || code.trim().isEmpty()) {
            return Result.error("验证码不能为空");
        }
        if (newPassword == null || newPassword.trim().isEmpty()) {
            return Result.error("新密码不能为空");
        }
        String pwdError = com.example.utils.PasswordValidator.validate(newPassword);
        if (pwdError != null) {
            return Result.error(pwdError);
        }

        // 根据角色查询用户手机号
        String phone = null;
        Integer userId = null;
        if ("ADMIN".equals(role)) {
            Admin admin = adminMapper.selectByUsername(username);
            if (admin == null) {
                return Result.error("该工号不存在");
            }
            phone = admin.getPhone();
            userId = admin.getId();
        } else if ("EMPLOYEE".equals(role)) {
            Employee employee = employeeMapper.selectByUsername(username);
            if (employee == null) {
                return Result.error("该工号不存在");
            }
            phone = employee.getPhone();
            userId = employee.getId();
        } else {
            return Result.error("角色错误");
        }

        // 核验短信验证码
        if (!smsService.verifyCode(phone, code)) {
            return Result.error("验证码错误或已过期");
        }

        // 重置密码（忘记密码流程，无需操作者验证）
        if ("ADMIN".equals(role)) {
            adminService.resetPasswordDirect(userId, newPassword);
        } else {
            employeeService.resetPassword(userId, newPassword);
        }

        return Result.success("密码重置成功,请使用新密码登录");
    }

    /**
     * 获取当前登录用户自己的信息
     * GET /api/auth/me
     * 需要认证，ADMIN/EMPLOYEE 均可访问，只能查自己
     */
    @GetMapping("/me")
    public Result<?> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        SecurityUser currentUser = (SecurityUser) auth.getPrincipal();

        if ("EMPLOYEE".equals(currentUser.getRole())) {
            Employee employee = employeeMapper.selectById(currentUser.getUserId());
            return Result.success(employee);
        } else {
            Admin admin = adminMapper.selectById(currentUser.getUserId());
            if (admin != null && admin.getIsSuper() != null && admin.getIsSuper() == 1) {
                admin.setRole("SUPER_ADMIN");
            }
            return Result.success(admin);
        }
    }

    /**
     * 修改当前登录用户自己的密码
     * PUT /api/auth/change-password
     * 需要认证，ADMIN/EMPLOYEE 均可访问
     * 验证旧密码后才允许修改
     */
    @PutMapping("/change-password")
    public Result<String> changePassword(@RequestBody Map<String, Object> params) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        SecurityUser currentUser = (SecurityUser) auth.getPrincipal();

        String oldPassword = (String) params.get("oldPassword");
        String newPassword = (String) params.get("newPassword");

        if (oldPassword == null || oldPassword.trim().isEmpty()) return Result.error("原密码不能为空");
        if (newPassword == null || newPassword.trim().isEmpty()) return Result.error("新密码不能为空");
        String pwdErr = com.example.utils.PasswordValidator.validate(newPassword);
        if (pwdErr != null) return Result.error(pwdErr);
        if (oldPassword.equals(newPassword)) return Result.error("新密码不能与原密码相同");

        if ("EMPLOYEE".equals(currentUser.getRole())) {
            Employee employee = employeeMapper.selectById(currentUser.getUserId());
            if (employee == null) return Result.error("用户不存在");
            if (!passwordEncoder.matches(oldPassword, employee.getPassword())) return Result.error("原密码不正确");
            employeeService.resetPassword(currentUser.getUserId(), newPassword);
        } else {
            Admin admin = adminMapper.selectById(currentUser.getUserId());
            if (admin == null) return Result.error("用户不存在");
            if (!passwordEncoder.matches(oldPassword, admin.getPassword())) return Result.error("原密码不正确");
            adminService.resetPasswordDirect(currentUser.getUserId(), newPassword);
        }
        return Result.success("密码修改成功");
    }

    /**
     * 更新当前登录用户自己的信息
     * PUT /api/auth/me
     * 需要认证，ADMIN/EMPLOYEE 均可访问
     * id 强制从 token 中取，防止越权修改他人信息
     */
    @PutMapping("/me")
    public Result<String> updateCurrentUser(@RequestBody Map<String, Object> params) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        SecurityUser currentUser = (SecurityUser) auth.getPrincipal();

        // 输入校验
        String name = params.get("name") != null ? ((String) params.get("name")).trim() : null;
        String phone = params.get("phone") != null ? ((String) params.get("phone")).trim() : null;
        String email = params.get("email") != null ? ((String) params.get("email")).trim() : null;

        if (name != null && name.isEmpty()) {
            return Result.error("姓名不能为空");
        }
        if (name != null && name.length() > 50) {
            return Result.error("姓名长度不能超过50个字符");
        }
        if (phone != null && !phone.isEmpty() && !phone.matches("^1[3-9]\\d{9}$")) {
            return Result.error("手机号格式不正确");
        }
        if (email != null && !email.isEmpty() && !email.matches("^\\S+@\\S+\\.\\w{2,}$")) {
            return Result.error("邮箱格式不正确");
        }

        if ("EMPLOYEE".equals(currentUser.getRole())) {
            Employee employee = new Employee();
            employee.setId(currentUser.getUserId());
            if (name != null) employee.setName(name);
            if (phone != null) employee.setPhone(phone);
            if (email != null) employee.setEmail(email);
            employeeService.updateById(employee);
        } else {
            Admin admin = new Admin();
            admin.setId(currentUser.getUserId());
            if (name != null) admin.setName(name);
            if (phone != null) admin.setPhone(phone);
            if (email != null) admin.setEmail(email);
            adminService.updateById(admin, currentUser.getUserId(), null);
        }
        return Result.success("更新成功");
    }
}
