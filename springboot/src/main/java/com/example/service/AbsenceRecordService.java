package com.example.service;

import com.example.entity.AbsenceRecord;
import com.example.exception.CustomException;
import com.example.mapper.AbsenceRecordMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 缺勤记录Service
 * Absence Record Service
 * 
 * 功能说明：
 * 1. 缺勤记录管理（增删改查）
 * 2. 缺勤统计（按员工、类型、时间段）
 * 3. 考勤报表
 */
@Service
public class AbsenceRecordService {

    @Resource
    private AbsenceRecordMapper absenceRecordMapper;
    
    @Autowired(required = false)
    private NotificationService notificationService;

    // ==================== 基础CRUD ====================

    /**
     * 添加缺勤记录
     * @param absenceRecord 缺勤记录对象
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer addAbsenceRecord(AbsenceRecord absenceRecord) {
        // 参数验证
        if (absenceRecord == null) {
            throw new CustomException("缺勤记录信息不能为空");
        }
        if (absenceRecord.getEmployeeId() == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (absenceRecord.getAbsenceDate() == null || absenceRecord.getAbsenceDate().trim().isEmpty()) {
            throw new CustomException("缺勤日期不能为空");
        }
        if (absenceRecord.getAbsenceType() == null || absenceRecord.getAbsenceType().trim().isEmpty()) {
            throw new CustomException("缺勤类型不能为空");
        }
        // 验证缺勤类型是否为允许的枚举值
        java.util.List<String> validAbsenceTypes = java.util.Arrays.asList("LATE", "EARLY", "ABSENT", "OTHER");
        if (!validAbsenceTypes.contains(absenceRecord.getAbsenceType().toUpperCase())) {
            throw new CustomException("缺勤类型不正确，仅允许：LATE/EARLY/ABSENT/OTHER");
        }

        // 检查是否已存在该日期+类型的记录（同天不同类型允许并存）
        int exists = absenceRecordMapper.checkExist(
            absenceRecord.getEmployeeId(),
            absenceRecord.getAbsenceDate(),
            absenceRecord.getAbsenceType()
        );
        if (exists > 0) {
            throw new CustomException("该员工在该日期已有相同类型的缺勤记录");
        }

        // 插入数据库
        int result = absenceRecordMapper.insert(absenceRecord);
        if (result <= 0) {
            throw new CustomException("添加缺勤记录失败");
        }
        
        // 发送通知给员工
        if (notificationService != null && absenceRecord.getEmployeeId() != null) {
            try {
                String content = "您有一条新的缺勤记录：" + absenceRecord.getAbsenceType();
                if (absenceRecord.getAbsenceDate() != null) {
                    content += "，日期：" + absenceRecord.getAbsenceDate();
                }
                if (absenceRecord.getReason() != null && !absenceRecord.getReason().trim().isEmpty()) {
                    content += "，原因：" + absenceRecord.getReason();
                }
                notificationService.sendToUser(
                    "缺勤记录通知",
                    content,
                    absenceRecord.getEmployeeId(),
                    "EMPLOYEE",
                    null
                );
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
        
        return absenceRecord.getId();
    }

    /**
     * 更新缺勤记录
     * @param absenceRecord 缺勤记录对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateAbsenceRecord(AbsenceRecord absenceRecord) {
        // 参数验证
        if (absenceRecord == null || absenceRecord.getId() == null) {
            throw new CustomException("缺勤记录ID不能为空");
        }
        // 验证缺勤类型（如果传入则必须合法）
        if (absenceRecord.getAbsenceType() != null && !absenceRecord.getAbsenceType().trim().isEmpty()) {
            java.util.List<String> validAbsenceTypes = java.util.Arrays.asList("LATE", "EARLY", "ABSENT", "OTHER");
            if (!validAbsenceTypes.contains(absenceRecord.getAbsenceType().toUpperCase())) {
                throw new CustomException("缺勤类型不正确，仅允许：LATE/EARLY/ABSENT/OTHER");
            }
        }

        // 检查记录是否存在
        AbsenceRecord existing = absenceRecordMapper.selectById(absenceRecord.getId());
        if (existing == null) {
            throw new CustomException("缺勤记录不存在");
        }

        // 将请求中非 null 的字段合并到 existing，实现局部更新
        // 未传入的字段保持数据库原值，避免覆盖为 null
        if (absenceRecord.getEmployeeId() != null) {
            existing.setEmployeeId(absenceRecord.getEmployeeId());
        }
        if (absenceRecord.getAbsenceDate() != null && !absenceRecord.getAbsenceDate().trim().isEmpty()) {
            existing.setAbsenceDate(absenceRecord.getAbsenceDate());
        }
        if (absenceRecord.getAbsenceType() != null && !absenceRecord.getAbsenceType().trim().isEmpty()) {
            existing.setAbsenceType(absenceRecord.getAbsenceType());
        }
        if (absenceRecord.getReason() != null) {
            existing.setReason(absenceRecord.getReason());
        }
        if (absenceRecord.getRemark() != null) {
            existing.setRemark(absenceRecord.getRemark());
        }

        // 更新数据库
        int result = absenceRecordMapper.updateById(existing);
        if (result <= 0) {
            throw new CustomException("更新缺勤记录失败");
        }
    }

    /**
     * 删除缺勤记录
     * @param recordId 记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAbsenceRecord(Integer recordId) {
        if (recordId == null) {
            throw new CustomException("记录ID不能为空");
        }

        AbsenceRecord existing = absenceRecordMapper.selectById(recordId);
        if (existing == null) {
            throw new CustomException("缺勤记录不存在");
        }

        int result = absenceRecordMapper.deleteById(recordId);
        if (result <= 0) {
            throw new CustomException("删除缺勤记录失败");
        }
    }

    /**
     * 批量删除缺勤记录
     * @param ids 记录ID列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchDelete(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new CustomException("ids不能为空");
        }
        if (ids.size() > 100) {
            throw new CustomException("单次最多删除100条");
        }
        for (Integer id : ids) {
            deleteAbsenceRecord(id);
        }
    }

    /**
     * 根据ID查询缺勤记录
     * @param recordId 记录ID
     * @return 缺勤记录对象
     */
    public AbsenceRecord getAbsenceRecordById(Integer recordId) {
        if (recordId == null) {
            throw new CustomException("记录ID不能为空");
        }

        AbsenceRecord record = absenceRecordMapper.selectById(recordId);
        if (record == null) {
            throw new CustomException("缺勤记录不存在");
        }

        return record;
    }

    // ==================== 查询功能 ====================

    /**
     * 查询员工的所有缺勤记录
     * @param employeeId 员工ID
     * @return 缺勤记录列表
     */
    public List<AbsenceRecord> getEmployeeAbsenceRecords(Integer employeeId) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        return absenceRecordMapper.selectByEmployeeId(employeeId);
    }

    /**
     * 查询员工某月的缺勤记录
     * @param employeeId 员工ID
     * @param yearMonth 年月（格式：yyyy-MM）
     * @return 缺勤记录列表
     */
    public List<AbsenceRecord> getEmployeeMonthlyRecords(Integer employeeId, String yearMonth) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (yearMonth == null || yearMonth.trim().isEmpty()) {
            throw new CustomException("年月不能为空");
        }

        return absenceRecordMapper.selectByEmployeeIdAndMonth(employeeId, yearMonth);
    }

    /**
     * 查询员工某时间段的缺勤记录
     * @param employeeId 员工ID
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 缺勤记录列表
     */
    public List<AbsenceRecord> getEmployeeRecordsByDateRange(Integer employeeId, 
                                                             String startDate, 
                                                             String endDate) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (startDate == null || endDate == null) {
            throw new CustomException("日期范围不能为空");
        }

        return absenceRecordMapper.selectByEmployeeIdAndDateRange(employeeId, startDate, endDate);
    }

    /**
     * 查询最近的缺勤记录
     * @param limit 数量限制
     * @return 缺勤记录列表
     */
    public List<AbsenceRecord> getRecentRecords(Integer limit) {
        if (limit == null || limit <= 0) {
            limit = 10;
        }
        return absenceRecordMapper.selectRecentRecords(limit);
    }

    /**
     * 查询某日期的所有缺勤记录
     * @param absenceDate 缺勤日期
     * @return 缺勤记录列表
     */
    public List<AbsenceRecord> getRecordsByDate(String absenceDate) {
        if (absenceDate == null || absenceDate.trim().isEmpty()) {
            throw new CustomException("日期不能为空");
        }
        return absenceRecordMapper.selectByDate(absenceDate);
    }

    // ==================== 统计功能 ====================

    /**
     * 统计员工的缺勤次数
     * @param employeeId 员工ID
     * @return 缺勤次数
     */
    public int countEmployeeAbsence(Integer employeeId) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        return absenceRecordMapper.countByEmployeeId(employeeId);
    }

    /**
     * 统计员工某年的缺勤次数
     * @param employeeId 员工ID
     * @param year 年份
     * @return 缺勤次数
     */
    public int countEmployeeYearlyAbsence(Integer employeeId, Integer year) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (year == null) {
            year = java.time.LocalDate.now().getYear();
        }
        return absenceRecordMapper.countByEmployeeIdAndYear(employeeId, year);
    }

    /**
     * 统计员工某类型的缺勤次数
     * @param employeeId 员工ID
     * @param absenceType 缺勤类型
     * @return 缺勤次数
     */
    public int countByType(Integer employeeId, String absenceType) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (absenceType == null || absenceType.trim().isEmpty()) {
            throw new CustomException("缺勤类型不能为空");
        }
        return absenceRecordMapper.countByEmployeeIdAndType(employeeId, absenceType);
    }

    /**
     * 获取员工缺勤统计报表
     * @param employeeId 员工ID
     * @param year 年份
     * @return 统计信息
     */
    public Map<String, Object> getEmployeeAbsenceStats(Integer employeeId, Integer year) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (year == null) {
            year = java.time.LocalDate.now().getYear();
        }

        // 统计总缺勤次数
        int totalCount = countEmployeeYearlyAbsence(employeeId, year);

        // 按类型统计
        int lateCount = countByType(employeeId, "LATE");
        int earlyLeaveCount = countByType(employeeId, "EARLY");
        int absentCount = countByType(employeeId, "ABSENT");
        int leaveCount = countByType(employeeId, "OTHER");

        Map<String, Object> stats = new HashMap<>();
        stats.put("employeeId", employeeId);
        stats.put("year", year);
        stats.put("totalCount", totalCount);
        stats.put("lateCount", lateCount);
        stats.put("earlyLeaveCount", earlyLeaveCount);
        stats.put("absentCount", absentCount);
        stats.put("leaveCount", leaveCount);

        return stats;
    }

    // ==================== 新增方法 ====================

    /**
     * 分页查询缺勤记录
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param employeeId 员工ID（可为空）
     * @param absenceType 缺勤类型（可为空）
     * @return 分页结果
     */
    public com.github.pagehelper.PageInfo<AbsenceRecord> selectPage(Integer pageNum, Integer pageSize,
                                                                     Integer employeeId, String absenceType, String employeeName,
                                                                     String username, String sortBy, String sortOrder) {
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.ABSENCE_RECORD_SORT_FIELDS, "absence_date DESC, create_time DESC");
        com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        AbsenceRecord condition = new AbsenceRecord();
        if (employeeId != null) {
            condition.setEmployeeId(employeeId);
        }
        if (absenceType != null && !absenceType.trim().isEmpty()) {
            condition.setAbsenceType(absenceType);
        }
        if (employeeName != null && !employeeName.trim().isEmpty()) {
            condition.setEmployeeName(employeeName);
        }
        if (username != null && !username.trim().isEmpty()) {
            condition.setUsername(username);
        }
        List<AbsenceRecord> list = absenceRecordMapper.selectAll(condition);
        return com.github.pagehelper.PageInfo.of(list);
    }

    /**
     * 根据ID查询（修改返回类型）
     * @param id 记录ID
     * @return 缺勤记录对象
     */
    public AbsenceRecord selectById(Integer id) {
        if (id == null) {
            throw new CustomException("记录ID不能为空");
        }
        AbsenceRecord record = absenceRecordMapper.selectById(id);
        if (record == null) {
            throw new CustomException("缺勤记录不存在");
        }
        return record;
    }

    /**
     * 月度统计（按日期分组）
     * @param yearMonth 年月（格式：yyyy-MM）
     * @return 统计结果列表
     */
    public List<Map<String, Object>> getMonthlyStats(String yearMonth) {
        if (yearMonth == null || yearMonth.trim().isEmpty()) {
            throw new CustomException("年月不能为空");
        }
        return absenceRecordMapper.getMonthlyStats(yearMonth);
    }

    /**
     * 按类型统计（某员工某年）
     * @param employeeId 员工ID
     * @param year 年份
     * @return 统计结果列表
     */
    public List<Map<String, Object>> getStatsByType(Integer employeeId, Integer year) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (year == null) {
            year = java.time.LocalDate.now().getYear();
        }
        List<Map<String, Object>> rows = absenceRecordMapper.getStatsByType(employeeId, year);

        // 补全缺失的缺勤类型，确保前端始终返回完整的4种类型（count为0）
        java.util.Set<String> existingTypes = new java.util.HashSet<>();
        for (Map<String, Object> row : rows) {
            existingTypes.add((String) row.get("absenceType"));
        }
        for (String type : new String[]{"LATE", "EARLY", "ABSENT", "OTHER"}) {
            if (!existingTypes.contains(type)) {
                Map<String, Object> empty = new HashMap<>();
                empty.put("absenceType", type);
                empty.put("count", 0);
                rows.add(empty);
            }
        }
        return rows;
    }

    /**
     * 部门缺勤排行
     * @param year 年份
     * @param limit 返回数量
     * @return 排行列表
     */
    public List<Map<String, Object>> getDepartmentRanking(Integer year, Integer limit) {
        if (year == null) {
            year = java.time.LocalDate.now().getYear();
        }
        if (limit == null || limit <= 0) {
            limit = 10;
        }
        return absenceRecordMapper.getDepartmentRanking(year, limit);
    }
}
