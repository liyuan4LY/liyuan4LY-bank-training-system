package com.example.controller;

import com.example.dto.BatchDeleteRequest;
import com.example.entity.AbsenceRecord;
import com.example.entity.Employee;
import com.example.mapper.EmployeeMapper;
import com.example.service.AbsenceRecordService;
import com.example.utils.Result;
import com.example.entity.SecurityUser;
import com.github.pagehelper.PageInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 缺勤记录Controller
 * Absence Record Controller
 *
 * 功能：
 * 1. 缺勤记录管理(增删改查)
 * 2. 员工查看自己的缺勤记录
 * 3. 缺勤统计
 */
@Validated
@RestController
@RequestMapping("/api/absence-record")
public class AbsenceRecordController {

    @Resource
    private AbsenceRecordService absenceRecordService;

    @Resource
    private EmployeeMapper employeeMapper;

    // ==================== 管理员操作 ====================

    /**
     * 添加缺勤记录
     * POST /api/absence-record/add
     * 权限: ADMIN
     *
     * @param absenceRecord 缺勤记录(包含employeeId、employeeName、absenceDate、absenceType、reason等)
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/add")
    public Result<Map<String, Object>> addAbsenceRecord(@RequestBody AbsenceRecord absenceRecord) {
        // 通过工号查找员工
        String username = absenceRecord.getUsername();
        if (username == null || username.trim().isEmpty()) {
            return Result.error("员工工号不能为空");
        }
        Employee employee = employeeMapper.selectByUsername(username.trim());
        if (employee == null) {
            return Result.error("员工工号不存在");
        }
        absenceRecord.setEmployeeId(employee.getId());

        Integer newId = absenceRecordService.addAbsenceRecord(absenceRecord);
        Map<String, Object> data = new HashMap<>();
        data.put("id", newId);
        return Result.success("缺勤记录添加成功", data);
    }

    /**
     * 更新缺勤记录
     * PUT /api/absence-record/update
     * 权限: ADMIN
     *
     * @param absenceRecord 缺勤记录
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/update")
    public Result<String> updateAbsenceRecord(@RequestBody AbsenceRecord absenceRecord) {
        absenceRecordService.updateAbsenceRecord(absenceRecord);
        return Result.success("缺勤记录更新成功");
    }

    /**
     * 删除缺勤记录
     * DELETE /api/absence-record/{id}
     * 权限: ADMIN
     *
     * @param id 缺勤记录ID
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @DeleteMapping("/batch")
    public Result<String> batchDeleteAbsenceRecords(@RequestBody BatchDeleteRequest request) {
        absenceRecordService.batchDelete(request.getIds());
        return Result.success("删除成功");
    }

    /**
     * 分页查询所有缺勤记录
     * GET /api/absence-record/page
     * 权限: ADMIN
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param employeeId 员工ID(可选)
     * @param absenceType 缺勤类型(可选: 迟到/早退/旷工/请假)
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/page")
    public Result<PageInfo<AbsenceRecord>> selectPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) Integer employeeId,
            @RequestParam(required = false) String absenceType,
            @RequestParam(required = false) String employeeName,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        PageInfo<AbsenceRecord> pageInfo = absenceRecordService.selectPage(
                pageNum, pageSize, employeeId, absenceType, employeeName, username, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 根据ID查询缺勤记录
     * GET /api/absence-record/{id}
     * 权限: ADMIN
     *
     * @param id 缺勤记录ID
     * @return 缺勤记录详情
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/{id}")
    public Result<AbsenceRecord> selectById(@PathVariable Integer id) {
        AbsenceRecord absenceRecord = absenceRecordService.selectById(id);
        return Result.success(absenceRecord);
    }

    // ==================== 员工操作 ====================

    /**
     * 查询我的缺勤记录
     * GET /api/absence-record/my-list
     * 权限: EMPLOYEE
     * 当前登录员工的 ID 直接从 JWT Token 读取，无需传参
     *
     * @return 缺勤记录列表
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @GetMapping("/my-list")
    public Result<List<AbsenceRecord>> getMyAbsenceRecords() {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        List<AbsenceRecord> list = absenceRecordService.getEmployeeAbsenceRecords(currentUser.getUserId());
        return Result.success(list);
    }

    /**
     * 分页查询我的缺勤记录
     * GET /api/absence-record/my-page
     * 权限: EMPLOYEE
     * 当前登录员工的 ID 从 JWT Token 读取
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param absenceType 缺勤类型(可选)
     * @return 分页数据
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @GetMapping("/my-page")
    public Result<PageInfo<AbsenceRecord>> getMyAbsenceRecordsPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String absenceType,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        PageInfo<AbsenceRecord> pageInfo = absenceRecordService.selectPage(pageNum, pageSize, currentUser.getUserId(), absenceType, null, null, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    // ==================== 统计功能 ====================

    /**
     * 月度统计（按日期分组）
     * GET /api/absence-record/monthly-stats
     * 权限: ADMIN
     *
     * @param yearMonth 年月(格式：yyyy-MM)
     * @return 月度缺勤统计
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/monthly-stats")
    public Result<List<Map<String, Object>>> getMonthlyStats(@RequestParam String yearMonth) {
        List<Map<String, Object>> stats = absenceRecordService.getMonthlyStats(yearMonth);
        return Result.success(stats);
    }

    /**
     * 按类型统计某员工的缺勤
     * GET /api/absence-record/stats-by-type
     * 权限: ADMIN
     *
     * @param employeeId 员工ID
     * @param year 年份(可选)
     * @return 按类型统计的缺勤数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/stats-by-type")
    public Result<List<Map<String, Object>>> getStatsByType(
            @RequestParam Integer employeeId,
            @RequestParam(required = false) Integer year) {
        List<Map<String, Object>> stats = absenceRecordService.getStatsByType(employeeId, year);
        return Result.success(stats);
    }

    /**
     * 部门缺勤排行
     * GET /api/absence-record/department-ranking
     * 权限: ADMIN
     *
     * @param year 年份(可选)
     * @param limit 返回数量(默认10)
     * @return 部门缺勤排行
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/department-ranking")
    public Result<List<Map<String, Object>>> getDepartmentRanking(
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "10") Integer limit) {
        List<Map<String, Object>> ranking = absenceRecordService.getDepartmentRanking(year, limit);
        return Result.success(ranking);
    }
}
