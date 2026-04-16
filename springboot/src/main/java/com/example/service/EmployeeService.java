package com.example.service;

import com.example.entity.Employee;
import com.example.exception.CustomException;
import com.example.mapper.EmployeeCourseMapper;
import com.example.mapper.EmployeeMapper;
import com.example.utils.PasswordUtil;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 员工Service
 * Employee Service
 * 
 * 功能说明：
 * 1. 员工信息管理（增删改查）
 * 2. 密码管理
 * 3. 统计功能
 */
@Service
public class EmployeeService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^\\S+@\\S+\\.\\w{2,}$");

    @Value("${server.port:8888}")
    private int serverPort;

    @Resource
    private EmployeeMapper employeeMapper;

    @Resource
    private EmployeeCourseMapper employeeCourseMapper;

    @Autowired(required = false)
    private NotificationService notificationService;

    // ==================== 基础CRUD ====================

    /**
     * 添加员工，返回新记录主键 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer add(Employee employee) {
        // 参数验证
        if (employee == null) {
            throw new CustomException("员工信息不能为空");
        }
        if (employee.getUsername() == null || employee.getUsername().trim().isEmpty()) {
            throw new CustomException("工号不能为空");
        }
        if (employee.getPassword() == null || employee.getPassword().trim().isEmpty()) {
            throw new CustomException("密码不能为空");
        }
        com.example.utils.PasswordValidator.validateOrThrow(employee.getPassword());
        if (employee.getName() == null || employee.getName().trim().isEmpty()) {
            throw new CustomException("姓名不能为空");
        }
        if (employee.getPhone() != null && !employee.getPhone().trim().isEmpty()
                && !PHONE_PATTERN.matcher(employee.getPhone().trim()).matches()) {
            throw new CustomException("手机号格式不正确");
        }
        if (employee.getEmail() != null && !employee.getEmail().trim().isEmpty()
                && !EMAIL_PATTERN.matcher(employee.getEmail().trim()).matches()) {
            throw new CustomException("邮箱格式不正确");
        }

        // 检查工号是否已存在
        Employee existing = employeeMapper.selectByUsername(employee.getUsername());
        if (existing != null) {
            throw new CustomException("工号已存在");
        }

        // 设置默认值
        if (employee.getRole() == null || employee.getRole().trim().isEmpty()) {
            employee.setRole("EMPLOYEE");
        }
        if (employee.getStatus() == null || employee.getStatus().trim().isEmpty()) {
            employee.setStatus("ACTIVE");
        }
        if (employee.getAvatar() == null || employee.getAvatar().trim().isEmpty()) {
            employee.setAvatar("http://localhost:" + serverPort + "/default-avatar.png");
        }

        // 加密密码
        employee.setPassword(PasswordUtil.encode(employee.getPassword()));

        // 插入数据库（@Options(useGeneratedKeys) 会将自增 id 回填到 employee.id）
        int result = employeeMapper.insert(employee);
        if (result <= 0) {
            throw new CustomException("添加员工失败");
        }
        return employee.getId();
    }

    /**
     * 批量删除员工（单条删除是 ids=[id] 的特例）
     * 删除前校验：员工存在 + 无活跃报名记录（非 DROPPED）
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchDelete(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new CustomException("ids不能为空");
        }
        if (ids.size() > 100) {
            throw new CustomException("单次最多删除100条");
        }

        // 先全量校验，任意一条不满足条件则整体回滚
        for (Integer id : ids) {
            Employee employee = employeeMapper.selectById(id);
            if (employee == null) {
                throw new CustomException("员工不存在，id=" + id);
            }
            int courseCount = employeeCourseMapper.countByEmployeeId(id);
            if (courseCount > 0) {
                throw new CustomException("员工[" + employee.getName() + "]存在" + courseCount + "条报名记录，无法删除");
            }
        }

        for (Integer id : ids) {
            employeeMapper.deleteById(id);
        }
    }

    /**
     * 更新员工信息
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateById(Employee employee) {
        // 参数验证
        if (employee == null || employee.getId() == null) {
            throw new CustomException("员工ID不能为空");
        }

        // 检查员工是否存在
        Employee existing = employeeMapper.selectById(employee.getId());
        if (existing == null) {
            throw new CustomException("员工不存在");
        }

        // 状态更新并入统一更新接口
        if (employee.getStatus() != null && !employee.getStatus().trim().isEmpty()) {
            if (!"ACTIVE".equals(employee.getStatus()) && !"INACTIVE".equals(employee.getStatus())) {
                throw new CustomException("状态值必须为ACTIVE或INACTIVE");
            }
        }

        // 若除 id 外无任何可更新字段，属于 no-op，直接返回，避免生成空 SET 子句
        boolean hasUpdate = employee.getName() != null || employee.getPhone() != null
                || employee.getEmail() != null || employee.getSex() != null
                || employee.getBirth() != null || employee.getAvatar() != null
                || employee.getDepartment() != null || employee.getPosition() != null
                || employee.getHireDate() != null || employee.getStatus() != null;
        if (!hasUpdate) {
            return;
        }

        employeeMapper.updateById(employee);
    }

    /**
     * 根据ID查询员工
     */
    public Employee selectById(Integer id) {
        if (id == null) {
            throw new CustomException("员工ID不能为空");
        }

        Employee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw new CustomException("员工不存在");
        }

        return employee;
    }

    /**
     * 分页查询员工（仅分页，全量请用 listAll）
     */
    public PageInfo<Employee> selectPage(Integer pageNum,
                                         Integer pageSize,
                                         Employee employee,
                                         String sortBy,
                                         String sortOrder) {
        if (pageNum == null || pageNum < 1) {
            throw new CustomException("pageNum必须大于等于1");
        }
        if (pageSize == null || pageSize < 1 || pageSize > 200) {
            throw new CustomException("pageSize必须在1到200之间");
        }

        String orderBy = com.example.utils.SortHelper.buildOrderBy(
                sortBy, sortOrder,
                com.example.utils.SortHelper.EMPLOYEE_SORT_FIELDS,
                "id DESC");
        PageHelper.startPage(pageNum, pageSize, orderBy);
        List<Employee> list = employeeMapper.selectByCondition(employee);
        return PageInfo.of(list);
    }

    /**
     * 全量查询在职员工列表，用于下拉选择等场景
     */
    public List<Employee> listAll() {
        return employeeMapper.selectActiveEmployees();
    }

    // ==================== 密码管理 ====================

    /**
     * 重置员工密码
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Integer employeeId, String newPassword) {
        // 参数验证
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (newPassword == null || newPassword.trim().isEmpty()) {
            throw new CustomException("新密码不能为空");
        }
        com.example.utils.PasswordValidator.validateOrThrow(newPassword);

        // 检查员工是否存在
        Employee employee = employeeMapper.selectById(employeeId);
        if (employee == null) {
            throw new CustomException("员工不存在");
        }

        // 加密新密码并更新
        String encodedPassword = PasswordUtil.encode(newPassword);
        
        // 创建Employee对象用于更新
        Employee updateEmployee = new Employee();
        updateEmployee.setId(employeeId);
        updateEmployee.setPassword(encodedPassword);
        
        int result = employeeMapper.updatePassword(updateEmployee);
        if (result <= 0) {
            throw new CustomException("重置密码失败");
        }
        
        // 发送通知给员工
        if (notificationService != null) {
            try {
                notificationService.sendToUser(
                    "密码重置通知",
                      "您的密码已被管理员重置为employee123456，请及时修改",
                    employeeId,
                    "EMPLOYEE",
                    null
                );
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    // ==================== 统计功能 ====================

    /**
     * 多条件小计员工数量
     * 不传任何条件时返回所有 EMPLOYEE 角色员工的总数
     */
    public int countByCondition(String department, String position, String sex, String status) {
        if (sex != null && !"男".equals(sex.trim()) && !"女".equals(sex.trim())) {
            throw new CustomException("性别只能为男或女");
        }
        if (status != null && !"ACTIVE".equals(status.trim()) && !"INACTIVE".equals(status.trim())) {
            throw new CustomException("状态只能为ACTIVE或INACTIVE");
        }
        return employeeMapper.countByCondition(
                department == null ? null : department.trim(),
                position  == null ? null : position.trim(),
                sex       == null ? null : sex.trim(),
                status    == null ? null : status.trim()
        );
    }
}
