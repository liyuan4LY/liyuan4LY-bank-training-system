package com.example.service;

import com.example.entity.Account;
import com.example.entity.Admin;
import com.example.exception.CustomException;
import com.example.mapper.AdminMapper;
import com.example.utils.PasswordUtil;
import com.example.utils.SecurityVerifyUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * AdminService
 *
 * Security notes:
 * - operatorId is injected by the Controller from JWT Token, never accepted from client body.
 * - update/delete/resetPassword auto-detect if target is SUPER_ADMIN and enforce verifyPassword.
 */
@Service
public class AdminService {

    @Resource
    private AdminMapper adminMapper;

    @Resource
    private SecurityVerifyUtil securityVerifyUtil;

    @Autowired(required = false)
    private RedisTemplate<String, String> redisTemplate;

    @Autowired(required = false)
    private NotificationService notificationService;

    private static final String LOGIN_FAIL_KEY_PREFIX = "login:fail:";
    private static final int MAX_FAIL_COUNT = 5;
    private static final int LOCK_TIME_MINUTES = 10;

    // ==================== Login ====================

    public Account login(Account account) {
        String username = account.getUsername();

        if (isAccountLocked(username)) {
            long remain = getRemainingLockTime(username);
            throw new CustomException("账号已锁定，请 " + remain + " 分钟后重试");
        }

        Account dbAccount = adminMapper.selectByUsername(username);
        if (dbAccount == null) {
            recordLoginFailure(username);
            throw new CustomException("账号不存在");
        }

        if (!PasswordUtil.matches(account.getPassword(), dbAccount.getPassword())) {
            recordLoginFailure(username);
            int failCount = getLoginFailCount(username);
            int remaining = MAX_FAIL_COUNT - failCount;
            if (remaining > 0) {
                throw new CustomException("密码错误，还可尝试 " + remaining + " 次");
            } else {
                throw new CustomException("失败次数过多，账号已锁定 " + LOCK_TIME_MINUTES + " 分钟");
            }
        }

        if (dbAccount instanceof Admin) {
            Admin dbAdmin = (Admin) dbAccount;
            if ("INACTIVE".equals(dbAdmin.getStatus())) {
                throw new CustomException("账号已被禁用");
            }
        }

        clearLoginFailure(username);
        return dbAccount;
    }

    private void recordLoginFailure(String username) {
        if (redisTemplate == null) return;
        String key = LOGIN_FAIL_KEY_PREFIX + username;
        String countStr = redisTemplate.opsForValue().get(key);
        int count = (countStr == null) ? 0 : Integer.parseInt(countStr);
        count++;
        if (count >= MAX_FAIL_COUNT) {
            redisTemplate.opsForValue().set(key, String.valueOf(count), LOCK_TIME_MINUTES, TimeUnit.MINUTES);
        } else {
            redisTemplate.opsForValue().set(key, String.valueOf(count), 1, TimeUnit.HOURS);
        }
    }

    private void clearLoginFailure(String username) {
        if (redisTemplate == null) return;
        redisTemplate.delete(LOGIN_FAIL_KEY_PREFIX + username);
    }

    private boolean isAccountLocked(String username) {
        return redisTemplate != null && getLoginFailCount(username) >= MAX_FAIL_COUNT;
    }

    private int getLoginFailCount(String username) {
        if (redisTemplate == null) return 0;
        String countStr = redisTemplate.opsForValue().get(LOGIN_FAIL_KEY_PREFIX + username);
        return (countStr == null) ? 0 : Integer.parseInt(countStr);
    }

    private long getRemainingLockTime(String username) {
        if (redisTemplate == null) return 0;
        Long expire = redisTemplate.getExpire(LOGIN_FAIL_KEY_PREFIX + username, TimeUnit.MINUTES);
        return (expire == null || expire < 0) ? 0 : expire;
    }

    // ==================== Admin CRUD ====================

    /**
     * Add a new admin account.
     */
    @Transactional(rollbackFor = Exception.class)
    public void add(Admin admin) {
        if (admin == null) throw new CustomException("管理员信息不能为空");
        if (admin.getUsername() == null || admin.getUsername().trim().isEmpty())
            throw new CustomException("用户名不能为空");
        if (admin.getPassword() == null || admin.getPassword().trim().isEmpty())
            throw new CustomException("密码不能为空");
        if (admin.getName() == null || admin.getName().trim().isEmpty())
            throw new CustomException("姓名不能为空");

        if (adminMapper.checkUsernameExists(admin.getUsername()) > 0)
            throw new CustomException("用户名已存在");

        if (admin.getIsSuper() == null) admin.setIsSuper(0);
        if (admin.getStatus() == null || admin.getStatus().trim().isEmpty()) admin.setStatus("ACTIVE");
        if (admin.getRole() == null || admin.getRole().trim().isEmpty()) admin.setRole("ADMIN");

        admin.setPassword(PasswordUtil.encode(admin.getPassword()));

        if (adminMapper.insert(admin) <= 0) throw new CustomException("添加管理员失败");
    }

    /**
     * Delete an admin.
     * If target is SUPER_ADMIN, verifyPassword is mandatory (second-factor check).
     *
     * @param id             Target admin ID
     * @param operatorId     Extracted from JWT by Controller - never client-supplied
     * @param verifyPassword Operator password (required when target is super admin)
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Integer id, Integer operatorId, String verifyPassword) {
        if (id == null) throw new CustomException("管理员ID不能为空");
        if (id.equals(operatorId)) throw new CustomException("不能删除自己的账号");

        Admin operator = adminMapper.selectById(operatorId);
        if (operator == null) throw new CustomException("操作者不存在");

        Admin target = adminMapper.selectById(id);
        if (target == null) throw new CustomException("管理员不存在");

        if (target.getIsSuper() != null && target.getIsSuper() == 1) {
            securityVerifyUtil.performSecondVerify(operator, target, verifyPassword);
            // 只当目标是活跃超管且是最后一个时才阻止删除
            if ("ACTIVE".equals(target.getStatus()) && adminMapper.countActiveSuperAdmins() <= 1)
                throw new CustomException("不能删除最后一个超级管理员");
        }

        adminMapper.deleteById(id);
        // 删除账号后同步踢出已登录会话
        if (redisTemplate != null) {
            redisTemplate.delete("token:" + target.getRole() + ":" + target.getId());
        }
    }

    /**
     * Batch delete admins within a single transaction.
     * Any failure rolls back all deletions in the batch.
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchDelete(List<Integer> ids, Integer operatorId, String verifyPassword) {
        for (Integer id : ids) {
            deleteById(id, operatorId, verifyPassword);
        }
    }

    /**
     * Update admin info.
     * If target is SUPER_ADMIN, verifyPassword is mandatory.
     *
     * @param admin          Update payload (must contain id)
     * @param operatorId     Extracted from JWT by Controller - never client-supplied
     * @param verifyPassword Operator password (required when target is super admin)
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateById(Admin admin, Integer operatorId, String verifyPassword) {
        if (admin == null || admin.getId() == null)
            throw new CustomException("管理员ID不能为空");

        // 校验 status 值（如果传了）
        if (admin.getStatus() != null && !"ACTIVE".equals(admin.getStatus()) && !"INACTIVE".equals(admin.getStatus()))
            throw new CustomException("状态只能为 ACTIVE 或 INACTIVE");

        Admin operator = adminMapper.selectById(operatorId);
        if (operator == null) throw new CustomException("操作者不存在");

        Admin target = adminMapper.selectById(admin.getId());
        if (target == null) throw new CustomException("管理员不存在");

        // 目标为超管时，任何字段的修改都需要二次验证
        if (target.getIsSuper() != null && target.getIsSuper() == 1) {
            securityVerifyUtil.performSecondVerify(operator, target, verifyPassword);
        }

        // 最后一个活跃超管保护：不能禁用当前仅剩的那个活跃超管
        if ("INACTIVE".equals(admin.getStatus()) && target.getIsSuper() != null && target.getIsSuper() == 1
                && !"INACTIVE".equals(target.getStatus())) {
            if (adminMapper.countActiveSuperAdmins() <= 1)
                throw new CustomException("不能禁用最后一个超级管理员");
        }

        // 若没有任何可更新字段，直接返回（避免生成空 SET 子句）
        if (admin.getName() == null && admin.getPhone() == null
                && admin.getEmail() == null && admin.getAvatar() == null
                && admin.getStatus() == null) {
            return;
        }

        adminMapper.updateById(admin);
        // 账号被禁用时，踢出已登录会话（删除 Redis Token）
        if ("INACTIVE".equals(admin.getStatus()) && redisTemplate != null) {
            redisTemplate.delete("token:" + target.getRole() + ":" + target.getId());
        }
    }

    /**
     * Query admin by ID.
     */
    public Admin selectById(Integer id) {
        if (id == null) throw new CustomException("管理员ID不能为空");
        Admin admin = adminMapper.selectById(id);
        if (admin == null) throw new CustomException("管理员不存在");
        return admin;
    }

    /**
     * Paginated query with optional filters: name, username, status.
     */
    public PageInfo<Admin> selectPage(Integer pageNum, Integer pageSize, Admin admin, String sortBy, String sortOrder) {
        String orderBy = com.example.utils.SortHelper.buildOrderBy(
                sortBy, sortOrder,
                com.example.utils.SortHelper.ADMIN_SORT_FIELDS,
                "is_super DESC, id ASC");
        PageHelper.startPage(pageNum, pageSize, orderBy);
        String name      = admin != null ? admin.getName()     : null;
        String username  = admin != null ? admin.getUsername() : null;
        String status    = admin != null ? admin.getStatus()   : null;
        Integer isSuper  = admin != null ? admin.getIsSuper()  : null;
        List<Admin> list = adminMapper.selectAllAdmins(name, username, status, isSuper);
        return PageInfo.of(list);
    }

    /**
     * Query all admins without pagination.
     */
    public List<Admin> selectAll() {
        return adminMapper.selectAllAdmins(null, null, null, null);
    }

    // ==================== Password ====================

    /**     * Direct password reset (used by the forgot-password / email-verification flow).
     * No operator identity or second-factor check — caller must have already verified the email code.
     *
     * @param adminId     Target admin ID
     * @param newPassword New plain-text password
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPasswordDirect(Integer adminId, String newPassword) {
        if (adminId == null) throw new CustomException("管理员ID不能为空");
        if (newPassword == null || newPassword.trim().isEmpty()) throw new CustomException("密码不能为空");
        com.example.utils.PasswordValidator.validateOrThrow(newPassword);

        if (adminMapper.selectById(adminId) == null) throw new CustomException("管理员不存在");
        if (adminMapper.updatePassword(adminId, PasswordUtil.encode(newPassword)) <= 0)
            throw new CustomException("密码重置失败");
    }

    /**     * Reset admin password to "admin".
     * If target is SUPER_ADMIN, verifyPassword is mandatory.
     *
     * @param targetId       Target admin ID
     * @param operatorId     Extracted from JWT by Controller - never client-supplied
     * @param verifyPassword Operator password (required when target is super admin)
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Integer targetId, Integer operatorId, String verifyPassword) {
        if (targetId == null) throw new CustomException("管理员ID不能为空");
        if (targetId.equals(operatorId))
            throw new CustomException("不能重置自己的密码，请使用修改密码功能");

        Admin operator = adminMapper.selectById(operatorId);
        if (operator == null) throw new CustomException("操作者不存在");

        Admin target = adminMapper.selectById(targetId);
        if (target == null) throw new CustomException("管理员不存在");

        if (target.getIsSuper() != null && target.getIsSuper() == 1) {
            securityVerifyUtil.performSecondVerify(operator, target, verifyPassword);
        }

        if (adminMapper.updatePassword(targetId, PasswordUtil.encode("admin123456")) <= 0)
            throw new CustomException("密码重置失败");

        if (notificationService != null) {
            try {
                notificationService.sendToUser(
                    "密码重置通知",
                      "您的密码已被重置为 admin123456，请尽快登录后修改密码。",
                    targetId, "ADMIN", operatorId
                );
            } catch (Exception e) {
                System.err.println("Failed to send notification: " + e.getMessage());
            }
        }
    }

    // ==================== Status ====================
}