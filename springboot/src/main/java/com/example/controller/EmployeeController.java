package com.example.controller;

import com.example.dto.BatchDeleteRequest;
import com.example.entity.Employee;
import com.example.service.EmployeeService;
import com.example.utils.Result;
import com.github.pagehelper.PageInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 员工Controller
 * Employee Controller
 *
 * 功能：
 * 1. 员工的增删改查(管理员权限)
 * 2. 重置密码
 * 3. 统计功能
 */
@RestController
@RequestMapping("/api/employee")
public class EmployeeController {

    @Resource
    private EmployeeService employeeService;

    /**
     * 分页查询员工列表
     * GET /api/employee/page
     * 权限: ADMIN
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param employee 查询条件(username、name、phone、department、position、status)
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/page")
    public Result<PageInfo<Employee>> selectPage(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder,
            Employee employee) {
        PageInfo<Employee> pageInfo = employeeService.selectPage(pageNum, pageSize, employee, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 全量查询在职员工列表（用于下拉选择等场景）
     * GET /api/employee/list
     * 权限: ADMIN
     *
     * @return 员工数组（status=ACTIVE）
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/list")
    public Result<List<Employee>> listAll() {
        return Result.success(employeeService.listAll());
    }

    /**
     * 根据ID查询员工
     * GET /api/employee/{id}
     * 权限: ADMIN/EMPLOYEE(查看自己)
     *
     * @param id 员工ID
     * @return 员工信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/{id}")
    public Result<Employee> selectById(@PathVariable Integer id) {
        Employee employee = employeeService.selectById(id);
        return Result.success(employee);
    }

    /**
     * 添加员工
     * POST /api/employee/add
     * 权限: ADMIN
     *
     * @param employee 员工信息
     * @return 新建记录的 id
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/add")
    public Result<Map<String, Object>> add(@RequestBody Employee employee) {
        Integer id = employeeService.add(employee);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        return Result.success(data);
    }

    /**
     * 更新员工信息
     * PUT /api/employee/update
     * 权限: ADMIN
     *
     * @param employee 员工信息
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/update")
    public Result<String> update(@RequestBody Employee employee) {
        employeeService.updateById(employee);
        return Result.success("更新员工成功");
    }

    /**
     * 批量删除员工（单条删除是 ids=[id] 的特例）
     * DELETE /api/employee/batch
     * 权限: ADMIN
     *
     * @param request 包含 ids 数组的请求体
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @DeleteMapping("/batch")
    public Result<String> batchDelete(@RequestBody BatchDeleteRequest request) {
        employeeService.batchDelete(request.getIds());
        return Result.success("删除成功");
    }

    /**
     * 重置员工密码(重置为123456)
     * PUT /api/employee/reset-password/{id}
     * 权限: ADMIN
     *
     * @param id 员工ID
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/reset-password/{id}")
    public Result<String> resetPassword(@PathVariable Integer id) {
        employeeService.resetPassword(id, "employee123456");
        return Result.success("密码已重置为employee123456");
    }

    // ==================== 统计功能 ====================

    /**
     * 通用统计员工数量
     * GET /api/employee/count
     * 权限: ADMIN
     *
     * @param dimension 统计维度：department 或 position
     * @param value 维度值
     * @return 员工数量
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/count")
    public Result<Map<String, Object>> count(@RequestParam(required = false) String department,
                                             @RequestParam(required = false) String position,
                                             @RequestParam(required = false) String sex,
                                             @RequestParam(required = false) String status) {
        int count = employeeService.countByCondition(department, position, sex, status);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", department);
        data.put("position", position);
        data.put("sex", sex);
        data.put("status", status);
        data.put("count", count);
        return Result.success(data);
    }
}
