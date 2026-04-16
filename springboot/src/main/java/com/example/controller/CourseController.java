package com.example.controller;

import com.example.entity.Course;
import com.example.entity.Employee;
import com.example.entity.EmployeeCourse;
import com.example.entity.SecurityUser;
import com.example.mapper.CourseMapper;
import com.example.mapper.EmployeeMapper;
import com.example.service.CourseService;
import com.example.utils.Result;
import com.github.pagehelper.PageInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import com.example.dto.BatchDeleteRequest;

import javax.annotation.Resource;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;
import java.util.Map;
import org.springframework.validation.annotation.Validated;

/**
 * 课程Controller
 * Course Controller
 *
 * 功能：
 * 1. 课程管理(增删改查)
 * 2. 选课管理(选课、退课、查询选课记录)
 * 3. 成绩录入
 * 4. 课程统计
 */
@Validated
@RestController
@RequestMapping("/api/course")
public class CourseController {

    @Resource
    private CourseService courseService;
    @Resource
    private EmployeeMapper employeeMapper;
    @Resource
    private CourseMapper courseMapper;

    // ==================== 课程管理 ====================

    /**
     * 分页查询课程列表
     * GET /api/course/page
     * 权限: ALL(所有用户都可查看课程)
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param course 查询条件(name/no/teacher/location 模糊；times/capacity/status 精确)
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/page")
    public Result<PageInfo<Course>> selectPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            Course course,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        PageInfo<Course> pageInfo = courseService.selectPage(pageNum, pageSize, course, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 查询全部 ACTIVE 课程（全量，不分页）
     * GET /api/course/list
     * 权限: ALL
     * 用于前端下拉选择器等需要全量课程列表的场景
     *
     * @return 所有状态为 ACTIVE 的课程列表
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/list")
    public Result<List<Course>> list() {
        return Result.success(courseService.getActiveCourses());
    }

    /**
     * 根据 ID 查询课程详情
     * GET /api/course/{id}
     * 权限: ALL
     *
     * @param id 课程ID
     * @return 课程信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/{id}")
    public Result<Course> selectById(@PathVariable Integer id) {
        Course course = courseService.selectById(id);
        return Result.success(course);
    }

    /**
     * 添加课程
     * POST /api/course/add
     * 权限: ADMIN
     *
     * @param course 课程信息
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/add")
    public Result<Integer> add(@RequestBody Course course) {
        Integer newId = courseService.add(course);
        return Result.success(newId);
    }

    /**
     * 更新课程信息
     * PUT /api/course/update
     * 权限: ADMIN
     *
     * @param course 课程信息
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/update")
    public Result<String> update(@RequestBody Course course) {
        courseService.updateById(course);
        return Result.success("更新课程成功");
    }

    /**
     * 删除课程（单条/批量）
     * DELETE /api/course/batch
     * 单条删除是 ids=[id] 的特例，与员工模块保持一致
     * 权限: ADMIN
     *
     * @param request 包含 ids 数组的请求体
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @DeleteMapping("/batch")
    public Result<String> delete(@RequestBody BatchDeleteRequest request) {
        courseService.deleteByIds(request.getIds());
        return Result.success("删除成功");
    }

    // ==================== 选课管理 ====================

    /**
     * 员工选课
     * POST /api/course/enroll
     * 权限: EMPLOYEE
     *
     * @param params 包含employeeId、courseId
     * @return 成功信息
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @PostMapping("/enroll")
    public Result<String> enrollCourse(@RequestBody Map<String, Object> params) {
        // 从 JWT 读取当前登录员工的 ID，不信任请求体中的 employeeId
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer courseId = (Integer) params.get("courseId");

        courseService.enrollCourse(currentUser.getUserId(), courseId);
        return Result.success("选课成功");
    }

    /**
     * 员工退课
     * POST /api/course/drop
     * 权限: EMPLOYEE
     *
     * @param params 包含employeeId、courseId
     * @return 成功信息
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @PostMapping("/drop")
    public Result<String> dropCourse(@RequestBody Map<String, Object> params) {
        // 从 JWT 读取当前登录员工的 ID，不信任请求体中的 employeeId
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer courseId = (Integer) params.get("courseId");

        courseService.dropCourse(currentUser.getUserId(), courseId);
        return Result.success("退课成功");
    }

    /**
     * 分页查询当前登录员工的选课记录
     * GET /api/course/enrollments
     * 权限: EMPLOYEE
     *
     * @param pageNum  页码（默认 1）
     * @param pageSize 每页条数（默认 10）
     * @return 分页数据
     */
    @PreAuthorize("hasRole('EMPLOYEE')")
    @GetMapping("/enrollments")
    public Result<PageInfo<EmployeeCourse>> getMyEnrollmentsPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String no,
            @RequestParam(required = false) String teacher,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Integer times,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        PageInfo<EmployeeCourse> pageInfo = courseService.getEmployeeCoursesPage(
                currentUser.getUserId(), status, name, no, teacher, location, times,
                sortBy, sortOrder, pageNum, pageSize);
        return Result.success(pageInfo);
    }

    /**
     * 分页查询选课记录(按课程ID)
     * GET /api/course/enrollments/page
     * 权限: ADMIN
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param courseId 课程ID(可选)
     * @param employeeId 员工ID(可选)
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/enrollments/page")
    public Result<PageInfo<EmployeeCourse>> getEnrollmentsPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) Integer courseId,
            @RequestParam(required = false) Integer employeeId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String employeeName,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String courseNo,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        PageInfo<EmployeeCourse> pageInfo = courseService.selectEnrollmentPage(employeeId, courseId, status, employeeName, name, username, courseNo, sortBy, sortOrder, pageNum, pageSize);
        return Result.success(pageInfo);
    }

    // ==================== 成绩录入 ====================

    /**
     * 录入成绩
     * PUT /api/course/record-grade
     * 权限: ADMIN
     *
     * @param params 包含employeeCourseId、score
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/record-grade")
    public Result<String> recordGrade(@RequestBody Map<String, Object> params) {
        Integer employeeCourseId = (Integer) params.get("employeeCourseId");

        // 处理score可能是Integer或Double的情况
        Double score;
        Object scoreObj = params.get("score");
        if (scoreObj instanceof Integer) {
            score = ((Integer) scoreObj).doubleValue();
        } else if (scoreObj instanceof Double) {
            score = (Double) scoreObj;
        } else if (scoreObj instanceof String) {
            score = Double.parseDouble((String) scoreObj);
        } else {
            return Result.error("成绩格式错误");
        }

        courseService.recordGrade(employeeCourseId, score);
        return Result.success("成绩录入成功");
    }

    // ==================== 管理员选退课 ====================

    /**
     * 管理员为指定员工选课
     * POST /api/course/admin-enroll
     * 权限: ADMIN + SUPER_ADMIN
     *
     * @param params 包含 username（员工用户名）、courseNo（课程编号）
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/admin-enroll")
    public Result<String> adminEnroll(@RequestBody Map<String, String> params) {
        String username = params.get("username");
        String courseNo = params.get("courseNo");
        if (username == null || username.isBlank()) {
            return Result.error("员工用户名不能为空");
        }
        if (courseNo == null || courseNo.isBlank()) {
            return Result.error("课程编号不能为空");
        }
        Employee employee = employeeMapper.selectByUsername(username.trim());
        if (employee == null) {
            return Result.error("用户名为 '" + username + "' 的员工不存在");
        }
        Course course = courseMapper.selectByNo(courseNo.trim());
        if (course == null) {
            return Result.error("编号为 '" + courseNo + "' 的课程不存在");
        }
        courseService.adminEnrollCourse(employee.getId(), course.getId());
        return Result.success("选课成功");
    }

    /**
     * 管理员将选课记录状态改为 DROPPED
     * POST /api/course/admin-drop
     * 权限: ADMIN + SUPER_ADMIN
     * 仅允许 ENROLLED → DROPPED，COMPLETED 状态拒绝
     *
     * @param params 包含 employeeCourseId
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/admin-drop")
    public Result<String> adminDrop(@RequestBody Map<String, Object> params) {
        Integer employeeCourseId = (Integer) params.get("employeeCourseId");
        courseService.adminDropCourse(employeeCourseId);
        return Result.success("退课成功");
    }

    // ==================== 结束 ====================
}
