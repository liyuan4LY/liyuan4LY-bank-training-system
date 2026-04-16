package com.example.controller;

import com.example.dto.BatchDeleteRequest;
import com.example.entity.Admin;
import com.example.entity.SecurityUser;
import com.example.service.AdminService;
import com.example.utils.Result;
import com.github.pagehelper.PageInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员Controller
 * Administrator Controller
 *
 * 功能：
 * 1. 管理员的增删改查（超级管理员专属）
 * 2. 重置密码
 * 3. 切换状态
 *
 * 安全说明：
 * - operatorId 统一从 JWT Token 自动提取，禁止客户端传入
 * - 修改/删除/重置密码接口自动检测目标是否为超管；若是，则强制要求 verifyPassword 二次验证
 */
@Validated
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Resource
    private AdminService adminService;

    /**
     * 分页查询管理员列表
     * GET /api/admin/page
     * 权限: SUPER_ADMIN
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param admin    查询条件（name、username、status）
     * @return 分页数据
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/page")
    public Result<PageInfo<Admin>> selectPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder,
            Admin admin) {
        PageInfo<Admin> pageInfo = adminService.selectPage(pageNum, pageSize, admin, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 查询所有管理员列表（不分页）
     * GET /api/admin/list
     * 权限: SUPER_ADMIN
     *
     * @return 全部管理员列表
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/list")
    public Result<List<Admin>> selectAll() {
        List<Admin> list = adminService.selectAll();
        return Result.success(list);
    }

    /**
     * 根据ID查询管理员
     * GET /api/admin/{id}
     * 权限: SUPER_ADMIN
     *
     * @param id 管理员ID
     * @return 管理员信息
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/{id}")
    public Result<Admin> selectById(@PathVariable Integer id) {
        Admin admin = adminService.selectById(id);
        return Result.success(admin);
    }

    /**
     * 添加管理员
     * POST /api/admin/add
     * 权限: SUPER_ADMIN
     *
     * @param admin 管理员信息
     * @return 成功信息
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping("/add")
    public Result<Map<String, Object>> add(@RequestBody Admin admin) {
        adminService.add(admin);
        Map<String, Object> data = new HashMap<>();
        data.put("id", admin.getId());
        return Result.success("添加成功", data);
    }

    /**
     * 更新管理员信息
     * PUT /api/admin/update
     * 权限: SUPER_ADMIN
     *
     * Body（flat JSON）：管理员字段 + 可选的 verifyPassword 字段
     * 若目标为超级管理员，verifyPassword 为必填（后端强制校验）
     * operatorId 由后端从 JWT 自动提取，不接受客户端传入
     *
     * @param params         请求体（含 id、各可更新字段、可选的 verifyPassword）
     * @param authentication Spring Security 认证信息（由 JWT 过滤器注入）
     * @return 成功信息
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/update")
    public Result<String> update(@RequestBody Map<String, Object> params, Authentication authentication) {
        SecurityUser currentUser = (SecurityUser) authentication.getPrincipal();
        Integer operatorId = currentUser.getUserId();
        Admin targetAdmin = convertToAdmin(params);
        String verifyPassword = (String) params.get("verifyPassword");
        adminService.updateById(targetAdmin, operatorId, verifyPassword);
        return Result.success("更新管理员成功");
    }

    /**
     * 删除管理员（支持单条与批量）
     * DELETE /api/admin/batch
     * 权限: SUPER_ADMIN
     *
     * Body：{"ids": [1,2,3], "verifyPassword": "xxx"}
     * 若目标中包含超级管理员，verifyPassword 为必填（后端强制校验）
     * operatorId 由后端从 JWT 自动提取，不接受客户端传入
     *
     * @param params         请求体（含 ids 数组和可选的 verifyPassword）
     * @param authentication Spring Security 认证信息
     * @return 成功信息
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/batch")
    public Result<String> batchDelete(@RequestBody Map<String, Object> params,
                                     Authentication authentication) {
        SecurityUser currentUser = (SecurityUser) authentication.getPrincipal();
        Integer operatorId = currentUser.getUserId();
        String verifyPassword = (String) params.get("verifyPassword");

        @SuppressWarnings("unchecked")
        List<Integer> ids = ((List<Number>) params.get("ids"))
                .stream().map(Number::intValue).collect(java.util.stream.Collectors.toList());
        if (ids.isEmpty()) {
            return Result.error("管理员ID列表不能为空");
        }

        adminService.batchDelete(ids, operatorId, verifyPassword);
        return Result.success("成功删除 " + ids.size() + " 个管理员");
    }

    /**
     * 重置管理员密码（统一重置为 admin）
     * PUT /api/admin/reset-password/{id}
     * 权限: SUPER_ADMIN
     *
     * Body（可选）：{"verifyPassword": "xxx"}
     * 若目标为超级管理员，verifyPassword 为必填（后端强制校验）
     * operatorId 由后端从 JWT 自动提取，不接受客户端传入
     *
     * @param id             目标管理员 ID
     * @param params         可选请求体（含 verifyPassword）
     * @param authentication Spring Security 认证信息
     * @return 成功信息
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/reset-password/{id}")
    public Result<String> resetPassword(@PathVariable Integer id,
                                        @RequestBody(required = false) Map<String, String> params,
                                        Authentication authentication) {
        SecurityUser currentUser = (SecurityUser) authentication.getPrincipal();
        Integer operatorId = currentUser.getUserId();
        String verifyPassword = params != null ? params.get("verifyPassword") : null;
        adminService.resetPassword(id, operatorId, verifyPassword);
        return Result.success("密码已重置为admin123456");
    }

    /**
     * 将请求 Map 转换为 Admin 对象（只映射可更新字段，忽略 verifyPassword 等非数据字段）
     */
    private Admin convertToAdmin(Map<String, Object> map) {
        Admin admin = new Admin();
        if (map.get("id") != null) admin.setId(((Number) map.get("id")).intValue());
        if (map.get("name") != null) admin.setName((String) map.get("name"));
        if (map.get("phone") != null) admin.setPhone((String) map.get("phone"));
        if (map.get("email") != null) admin.setEmail((String) map.get("email"));
        if (map.get("avatar") != null) admin.setAvatar((String) map.get("avatar"));
        if (map.get("status") != null) admin.setStatus((String) map.get("status"));
        return admin;
    }
}
