package com.example.service;

import com.example.entity.Course;
import com.example.entity.Employee;
import com.example.entity.EmployeeCourse;
import com.example.exception.CustomException;
import com.example.mapper.CourseMapper;
import com.example.mapper.EmployeeCourseMapper;
import com.example.mapper.EmployeeMapper;
import com.example.utils.SortHelper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 课程Service
 * Course Service
 * 
 * 功能说明：
 * 1. 课程信息管理（增删改查）
 * 2. 选课管理（报名、退课、查询）
 * 3. 课程统计（报名人数、容量、热门课程）
 * 4. 课程查询（即将开始、有名额等）
 */
@Service
public class CourseService {

    @Resource
    private CourseMapper courseMapper;

    @Resource
    private EmployeeCourseMapper employeeCourseMapper;

    @Resource
    private EmployeeMapper employeeMapper;
    
    @Autowired(required = false)
    private NotificationService notificationService;

    // ==================== 基础CRUD ====================

    /**
     * 添加课程
     * @param course 课程对象
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer add(Course course) {
        // 参数验证
        if (course == null) {
            throw new CustomException("课程信息不能为空");
        }
        if (course.getName() == null || course.getName().trim().isEmpty()) {
            throw new CustomException("课程名称不能为空");
        }
        if (course.getNo() == null || course.getNo().trim().isEmpty()) {
            throw new CustomException("课程编号不能为空");
        }

        // 日期格式校验（yyyy-MM-dd）
        validateDateFormat(course.getStartDate(), "开始日期");
        validateDateFormat(course.getEndDate(), "结束日期");

        // 结束日期不得早于开始日期
        if (course.getStartDate() != null && !course.getStartDate().trim().isEmpty()
                && course.getEndDate() != null && !course.getEndDate().trim().isEmpty()) {
            LocalDate start = LocalDate.parse(course.getStartDate());
            LocalDate end = LocalDate.parse(course.getEndDate());
            if (end.isBefore(start)) {
                throw new CustomException("结束日期不能早于开始日期");
            }
        }

        // 课时格式校验（如传入，必须为非负整数字符串）
        if (course.getTimes() != null && !course.getTimes().trim().isEmpty()) {
            try {
                int t = Integer.parseInt(course.getTimes().trim());
                if (t < 0) {
                    throw new CustomException("课时不能为负数");
                }
            } catch (NumberFormatException e) {
                throw new CustomException("课时格式不正确，请输入非负整数（例如 40）");
            }
        }

        // 容量校验
        if (course.getCapacity() != null && course.getCapacity() <= 0) {
            throw new CustomException("课程容量必须大于 0");
        }

        // 状态枚举校验
        if (course.getStatus() != null && !course.getStatus().trim().isEmpty()) {
            if (!course.getStatus().equals("ACTIVE") && !course.getStatus().equals("INACTIVE")) {
                throw new CustomException("课程状态值不合法，只允许 ACTIVE 或 INACTIVE");
            }
        }

        // 检查课程编号是否重复
        Course existingCourse = courseMapper.selectByNo(course.getNo());
        if (existingCourse != null) {
            throw new CustomException("课程编号已存在");
        }

        // 设置默认值
        if (course.getTimes() == null || course.getTimes().trim().isEmpty()) {
            course.setTimes("0");
        }
        if (course.getCapacity() == null) {
            course.setCapacity(30); // 默认容量30人
        }
        if (course.getEnrolled() == null) {
            course.setEnrolled(0);
        }
        if (course.getStatus() == null || course.getStatus().trim().isEmpty()) {
            course.setStatus("ACTIVE");
        }

        courseMapper.insert(course);
        return course.getId();
    }


    /**
     * 批量删除课程
     * @param ids 课程ID列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new CustomException("课程ID列表不能为空");
        }
        // 先逐条校验，任一失败抛出异常并回滚整个事务
        for (Integer id : ids) {
            Course existingCourse = courseMapper.selectById(id);
            if (existingCourse == null) {
                throw new CustomException("课程不存在（ID=" + id + "）");
            }
            int enrollCount = employeeCourseMapper.countByCourseId(id);
            if (enrollCount > 0) {
                throw new CustomException("课程「" + existingCourse.getName() + "」还有 " + enrollCount + " 名员工正在报名中，不能删除");
            }
        }
        courseMapper.deleteByIds(ids);
    }

    /**
     * 更新课程信息
     * @param course 课程对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateById(Course course) {
        if (course == null || course.getId() == null) {
            throw new CustomException("课程ID不能为空");
        }

        // 检查课程是否存在
        Course existingCourse = courseMapper.selectById(course.getId());
        if (existingCourse == null) {
            throw new CustomException("课程不存在");
        }

        // 日期格式校验（仅在传入了日期字段时才校验）
        validateDateFormat(course.getStartDate(), "开始日期");
        validateDateFormat(course.getEndDate(), "结束日期");

        // 结束日期不得早于开始日期（对更新场景，未传的一端用 existing 补足）
        {
            String rawStart = course.getStartDate() != null ? course.getStartDate() : existingCourse.getStartDate();
            String rawEnd = course.getEndDate() != null ? course.getEndDate() : existingCourse.getEndDate();
            if (rawStart != null && !rawStart.trim().isEmpty() && rawEnd != null && !rawEnd.trim().isEmpty()) {
                LocalDate start = LocalDate.parse(rawStart);
                LocalDate end = LocalDate.parse(rawEnd);
                if (end.isBefore(start)) {
                    throw new CustomException("结束日期不能早于开始日期");
                }
            }
        }

        // 课时格式校验
        if (course.getTimes() != null && !course.getTimes().trim().isEmpty()) {
            try {
                int t = Integer.parseInt(course.getTimes().trim());
                if (t < 0) {
                    throw new CustomException("课时不能为负数");
                }
            } catch (NumberFormatException e) {
                throw new CustomException("课时格式不正确，请输入非负整数（例如 40）");
            }
        }

        // 容量校验（不能<=0，且不能小于当前已报名人数）
        if (course.getCapacity() != null) {
            if (course.getCapacity() <= 0) {
                throw new CustomException("课程容量必须大于 0");
            }
            if (course.getCapacity() < existingCourse.getEnrolled()) {
                throw new CustomException("容量不能小于当前已报名人数（" + existingCourse.getEnrolled() + " 人）");
            }
        }

        // 状态枚举校验
        if (course.getStatus() != null && !course.getStatus().trim().isEmpty()) {
            if (!course.getStatus().equals("ACTIVE") && !course.getStatus().equals("INACTIVE")) {
                throw new CustomException("课程状态值不合法，只允许 ACTIVE 或 INACTIVE");
            }
        }

        // 如果修改了课程编号，检查是否重复
        if (course.getNo() != null && !course.getNo().equals(existingCourse.getNo())) {
            Course duplicate = courseMapper.selectByNo(course.getNo());
            if (duplicate != null) {
                throw new CustomException("课程编号已存在");
            }
        }

        courseMapper.updateById(course);
    }

    /**
     * 校验日期字符串格式为 yyyy-MM-dd（null 或空串直接跳过）
     */
    private void validateDateFormat(String date, String fieldName) {
        if (date == null || date.trim().isEmpty()) {
            return;
        }
        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new CustomException(fieldName + "格式不正确，请使用 yyyy-MM-dd 格式（例如 2025-05-01）");
        }
    }

    /**
     * 根据ID查询课程
     * @param id 课程ID
     * @return 课程对象
     */
    public Course selectById(Integer id) {
        if (id == null) {
            throw new CustomException("课程ID不能为空");
        }
        Course course = courseMapper.selectById(id);
        if (course == null) {
            throw new CustomException("课程不存在");
        }
        return course;
    }

    /**
     * 分页查询课程
     * @param pageNum  页码
     * @param pageSize 每页数量
     * @param course   查询条件
     * @param sortBy   排序字段：POST enrolled → ORDER BY enrolled DESC；默认 id DESC
     * @return 分页结果
     */
    public PageInfo<Course> selectPage(Integer pageNum, Integer pageSize, Course course, String sortBy, String sortOrder) {
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.COURSE_SORT_FIELDS, "id DESC");
        PageHelper.startPage(pageNum, pageSize, orderBy);
        List<Course> courseList = courseMapper.selectAll(course, null);
        return PageInfo.of(courseList);
    }

    // ==================== 选课管理 ====================

    /**
     * 员工选课（报名课程）
     * @param employeeId 员工ID
     * @param courseId 课程ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void enrollCourse(Integer employeeId, Integer courseId) {
        // 参数验证
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (courseId == null) {
            throw new CustomException("课程ID不能为空");
        }

        // 检查课程是否存在
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new CustomException("课程不存在");
        }

        // 检查员工是否存在
        Employee employee = employeeMapper.selectById(employeeId);
        if (employee == null) {
            throw new CustomException("员工不存在");
        }

        // 检查课程状态
        if (!"ACTIVE".equals(course.getStatus())) {
            throw new CustomException("该课程已停用，无法报名");
        }

        // 检查是否存在 ENROLLED/COMPLETED 记录（selectByCondition 过滤 DROPPED，返回 null = 未选或已退）
        EmployeeCourse condition = new EmployeeCourse();
        condition.setEmployeeId(employeeId);
        condition.setCourseId(courseId);
        EmployeeCourse existing = employeeCourseMapper.selectByCondition(condition);
        if (existing != null) {
            throw new CustomException("您已选过该课程");
        }

        // 检查课程容量
        if (course.getCapacity() != null && course.getEnrolled() >= course.getCapacity()) {
            throw new CustomException("该课程名额已满");
        }

        // 查询是否存在 DROPPED 记录（有则复用，避免同一员工对同一课程出现多条记录）
        EmployeeCourse droppedRecord = employeeCourseMapper.selectDroppedByCourseAndEmployee(employeeId, courseId);
        if (droppedRecord != null) {
            // 复用记录：DROPPED → ENROLLED
            int updateResult = employeeCourseMapper.updateStatus(droppedRecord.getId(), "ENROLLED");
            if (updateResult <= 0) {
                throw new CustomException("选课失败");
            }
        } else {
            // 无历史记录，插入新记录
            EmployeeCourse employeeCourse = new EmployeeCourse();
            employeeCourse.setEmployeeId(employeeId);
            employeeCourse.setCourseId(courseId);
            int insertResult = employeeCourseMapper.insert(employeeCourse);
            if (insertResult <= 0) {
                throw new CustomException("选课失败");
            }
        }

        // 更新课程已报名人数
        int updateResult = courseMapper.incrementEnrolled(courseId);
        if (updateResult <= 0) {
            throw new CustomException("更新课程人数失败");
        }
        
        // 发送通知给员工
        if (notificationService != null) {
            try {
                notificationService.sendToUser(
                    "选课成功",
                    "您已成功报名课程：" + course.getName(),
                    employeeId,
                    "EMPLOYEE",
                    null
                );
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    /**
     * 员工退课
     * @param employeeId 员工ID
     * @param courseId 课程ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void dropCourse(Integer employeeId, Integer courseId) {
        // 参数验证
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (courseId == null) {
            throw new CustomException("课程ID不能为空");
        }

        // 检查选课记录是否存在（selectByCondition已过滤DROPPED，返回null即未选课或已退过）
        EmployeeCourse condition = new EmployeeCourse();
        condition.setEmployeeId(employeeId);
        condition.setCourseId(courseId);
        EmployeeCourse existing = employeeCourseMapper.selectByCondition(condition);
        if (existing == null) {
            throw new CustomException("未找到选课记录");
        }

        // 检查选课状态：已完成的课程不允许退课
        if ("COMPLETED".equals(existing.getStatus())) {
            throw new CustomException("已完成的课程不能退课");
        }

        // 检查退课截止时间：课程已开始则不允许退课
        Course course = courseMapper.selectById(courseId);
        if (course != null && course.getStartDate() != null && !course.getStartDate().isEmpty()) {
            try {
                LocalDate startDate = LocalDate.parse(course.getStartDate());
                if (LocalDate.now().isAfter(startDate)) {
                    throw new CustomException("课程已于 " + course.getStartDate() + " 开始，不允许退课");
                }
            } catch (DateTimeParseException ignored) {
                // 日期格式异常，不阻塞退课逻辑
            }
        }

        // 删除选课记录（软删除：更新状态为DROPPED，保留历史记录）
        int deleteResult = employeeCourseMapper.updateStatus(existing.getId(), "DROPPED");
        if (deleteResult <= 0) {
            throw new CustomException("退课失败");
        }

        // 更新课程已报名人数
        int updateResult = courseMapper.decrementEnrolled(courseId);
        if (updateResult <= 0) {
            throw new CustomException("更新课程人数失败");
        }

        // 发送通知给员工（复用上方已查询的 course 对象）
        if (notificationService != null) {
            try {
                if (course != null) {
                    notificationService.sendToUser(
                        "退课成功",
                        "您已成功退出课程：" + course.getName(),
                        employeeId,
                        "EMPLOYEE",
                        null
                    );
                }
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    /**
     * 分页查询员工自己的选课记录（3.8）
     * @param employeeId 员工ID（从 JWT 获取）
     * @param pageNum    页码
     * @param pageSize   每页条数
     */
    public PageInfo<EmployeeCourse> getEmployeeCoursesPage(Integer employeeId, String status,
                                                              String name, String no, String teacher,
                                                              String location, Integer times,
                                                              String sortBy, String sortOrder,
                                                              Integer pageNum, Integer pageSize) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.EMPLOYEE_COURSE_SORT_FIELDS, "ec.enroll_time DESC, ec.id DESC");
        PageHelper.startPage(pageNum, pageSize, orderBy);
        EmployeeCourse condition = new EmployeeCourse();
        condition.setEmployeeId(employeeId);
        if (status != null && !status.trim().isEmpty()) condition.setStatus(status);
        if (name != null && !name.trim().isEmpty()) condition.setName(name.trim());
        if (no != null && !no.trim().isEmpty()) condition.setNo(no.trim());
        if (teacher != null && !teacher.trim().isEmpty()) condition.setTeacher(teacher.trim());
        if (location != null && !location.trim().isEmpty()) condition.setLocation(location.trim());
        if (times != null) condition.setTimes(times);
        List<EmployeeCourse> list = employeeCourseMapper.selectAll(condition);
        return new PageInfo<>(list);
    }

    /**
     * 管理员为指定员工选课（3.10）
     * 逻辑与员工自助选课一致，employeeId 来自 Body 而非 Token
     * 有 DROPPED 记录时复用（DROPPED→ENROLLED），否则新增
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminEnrollCourse(Integer employeeId, Integer courseId) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }
        if (courseId == null) {
            throw new CustomException("课程ID不能为空");
        }

        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new CustomException("课程不存在");
        }
        Employee employee = employeeMapper.selectById(employeeId);
        if (employee == null) {
            throw new CustomException("员工不存在");
        }
        if (!"ACTIVE".equals(course.getStatus())) {
            throw new CustomException("该课程已停用，无法报名");
        }

        // 检查是否存在 ENROLLED/COMPLETED 记录
        EmployeeCourse condition = new EmployeeCourse();
        condition.setEmployeeId(employeeId);
        condition.setCourseId(courseId);
        EmployeeCourse existing = employeeCourseMapper.selectByCondition(condition);
        if (existing != null) {
            throw new CustomException("该员工已选过此课程");
        }

        // 容量检查（管理员操作同样受约束）
        if (course.getCapacity() != null && course.getEnrolled() >= course.getCapacity()) {
            throw new CustomException("该课程名额已满");
        }

        // 有 DROPPED 记录则复用，保证唯一性
        EmployeeCourse droppedRecord = employeeCourseMapper.selectDroppedByCourseAndEmployee(employeeId, courseId);
        if (droppedRecord != null) {
            int res = employeeCourseMapper.updateStatus(droppedRecord.getId(), "ENROLLED");
            if (res <= 0) throw new CustomException("选课失败");
        } else {
            EmployeeCourse ec = new EmployeeCourse();
            ec.setEmployeeId(employeeId);
            ec.setCourseId(courseId);
            ec.setName(course.getName());
            ec.setNo(course.getNo());
            int res = employeeCourseMapper.insert(ec);
            if (res <= 0) throw new CustomException("选课失败");
        }

        int updateResult = courseMapper.incrementEnrolled(courseId);
        if (updateResult <= 0) throw new CustomException("更新课程人数失败");

        if (notificationService != null) {
            try {
                notificationService.sendToUser(
                    "选课成功",
                    "管理员已为您报名课程：" + course.getName(),
                    employeeId,
                    "EMPLOYEE",
                    null
                );
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    /**
     * 管理员将选课记录状态改为 DROPPED（3.11）
     * 仅允许 ENROLLED → DROPPED，COMPLETED 状态拒绝操作
     * 不受退课截止时间限制
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminDropCourse(Integer employeeCourseId) {
        if (employeeCourseId == null) {
            throw new CustomException("选课记录ID不能为空");
        }

        EmployeeCourse record = employeeCourseMapper.selectById(employeeCourseId);
        if (record == null) {
            throw new CustomException("选课记录不存在");
        }
        if ("DROPPED".equals(record.getStatus())) {
            throw new CustomException("该记录已是退课状态");
        }
        if ("COMPLETED".equals(record.getStatus())) {
            throw new CustomException("已完成的选课记录不允许退课");
        }

        // ENROLLED → DROPPED
        int res = employeeCourseMapper.updateStatus(employeeCourseId, "DROPPED");
        if (res <= 0) throw new CustomException("退课失败");

        int updateResult = courseMapper.decrementEnrolled(record.getCourseId());
        if (updateResult <= 0) throw new CustomException("更新课程人数失败");

        if (notificationService != null) {
            try {
                Course course = courseMapper.selectById(record.getCourseId());
                if (course != null) {
                    notificationService.sendToUser(
                        "退课通知",
                        "管理员已将您从课程中退课：" + course.getName(),
                        record.getEmployeeId(),
                        "EMPLOYEE",
                        null
                    );
                }
            } catch (Exception e) {
                System.err.println("发送通知失败: " + e.getMessage());
            }
        }
    }

    /**
     * 查询课程的所有选课员工
     * @param courseId 课程ID
     * @return 选课记录列表
     */
    public List<EmployeeCourse> getCourseEmployees(Integer courseId) {
        if (courseId == null) {
            throw new CustomException("课程ID不能为空");
        }
        return employeeCourseMapper.selectByCourseId(courseId);
    }

    // ==================== 课程查询 ====================

    /**
     * 查询所有可用课程
     * @return 可用课程列表
     */
    public List<Course> getActiveCourses() {
        return courseMapper.selectActiveCourses();
    }

    /**
     * 查询即将开始的课程（未来30天内）
     * @return 即将开始的课程列表
     */
    public List<Course> getUpcomingCourses() {
        return courseMapper.selectUpcomingCourses();
    }

    /**
     * 查询还有名额的课程
     * @return 有名额的课程列表
     */
    public List<Course> getAvailableCourses() {
        return courseMapper.selectAvailableCourses();
    }

    // ==================== 统计功能 ====================

    /**
     * 统计课程报名情况
     * @param courseId 课程ID
     * @return 统计信息（已报名人数、课程容量、剩余名额）
     */
    public Map<String, Object> getCourseEnrollmentStats(Integer courseId) {
        if (courseId == null) {
            throw new CustomException("课程ID不能为空");
        }

        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new CustomException("课程不存在");
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("courseId", courseId);
        stats.put("courseName", course.getName());
        stats.put("enrolled", course.getEnrolled());
        stats.put("capacity", course.getCapacity());
        
        if (course.getCapacity() != null) {
            stats.put("remaining", course.getCapacity() - course.getEnrolled());
            stats.put("enrollmentRate", String.format("%.2f%%", 
                (course.getEnrolled() * 100.0 / course.getCapacity())));
        } else {
            stats.put("remaining", null);
            stats.put("enrollmentRate", "无限制");
        }

        return stats;
    }

    /**
     * 统计员工选课情况
     * @param employeeId 员工ID
     * @return 统计信息（总选课数、已完成数）
     */
    public Map<String, Object> getEmployeeEnrollmentStats(Integer employeeId) {
        if (employeeId == null) {
            throw new CustomException("员工ID不能为空");
        }

        int totalCourses = employeeCourseMapper.countByEmployeeId(employeeId);
        List<EmployeeCourse> completedCourses = employeeCourseMapper.selectCompletedByEmployeeId(employeeId);

        Map<String, Object> stats = new HashMap<>();
        stats.put("employeeId", employeeId);
        stats.put("totalCourses", totalCourses);
        stats.put("completedCourses", completedCourses.size());
        stats.put("inProgressCourses", totalCourses - completedCourses.size());

        return stats;
    }

    /**
     * 统计所有活跃课程总数
     * @return 课程总数
     */
    public int countActiveCourses() {
        return courseMapper.countActiveCourses();
    }

    // ==================== 成绩管理 ====================

    /**
     * 录入成绩（管理员）
     * 录入成绩后，状态自动改为COMPLETED
     * 
     * @param employeeCourseId 选课记录ID
     * @param score 成绩（0-100）
     */
    @Transactional(rollbackFor = Exception.class)
    public void recordGrade(Integer employeeCourseId, Double score) {
        // 参数验证
        if (employeeCourseId == null) {
            throw new CustomException("选课记录ID不能为空");
        }
        if (score == null) {
            throw new CustomException("成绩不能为空");
        }
        if (score < 0 || score > 100) {
            throw new CustomException("成绩必须在0-100之间");
        }

        // 检查选课记录是否存在
        EmployeeCourse employeeCourse = employeeCourseMapper.selectById(employeeCourseId);
        if (employeeCourse == null) {
            throw new CustomException("选课记录不存在");
        }

        // 只能给ENROLLED状态的记录录入成绩
        if (!"ENROLLED".equals(employeeCourse.getStatus())) {
            throw new CustomException("只能给已报名状态的选课记录录入成绩");
        }

        // 更新成绩
        java.math.BigDecimal scoreDecimal = new java.math.BigDecimal(score.toString());
        int scoreResult = employeeCourseMapper.updateScore(employeeCourseId, scoreDecimal);
        if (scoreResult <= 0) {
            throw new CustomException("更新成绩失败");
        }

        // 更新状态为COMPLETED
        int statusResult = employeeCourseMapper.updateStatus(employeeCourseId, "COMPLETED");
        if (statusResult <= 0) {
            throw new CustomException("更新状态失败");
        }
    }

    // ==================== 新增方法 ====================

    /**
     * 分页查询选课记录（支持按 employeeId 和/或 courseId 过滤，AND 条件，均可选）
     * @param employeeId 员工ID（可为 null）
     * @param courseId   课程ID（可为 null）
     * @param pageNum    页码
     * @param pageSize   每页数量
     * @return 分页结果
     */
    public PageInfo<EmployeeCourse> selectEnrollmentPage(
            Integer employeeId, Integer courseId, String status, String employeeName, String name,
            String username, String courseNo,
            String sortBy, String sortOrder, Integer pageNum, Integer pageSize) {
        String orderBy = SortHelper.buildOrderBy(sortBy, sortOrder,
                SortHelper.ENROLLMENT_SORT_FIELDS, "enroll_time DESC, id DESC");
        PageHelper.startPage(pageNum, pageSize, orderBy);
        List<EmployeeCourse> list = employeeCourseMapper.selectPageByCondition(employeeId, courseId, status, employeeName, name, username, courseNo);
        return PageInfo.of(list);
    }
}
