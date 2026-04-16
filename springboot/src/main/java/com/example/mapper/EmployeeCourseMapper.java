package com.example.mapper;

import com.example.entity.EmployeeCourse;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 员工选课记录数据访问接口
 * 对应数据库表：employee_course
 */
@Mapper
public interface EmployeeCourseMapper {

    /**
     * 新增选课记录
     */
    @Insert("INSERT INTO employee_course (employee_id, course_id, status) " +
            "VALUES (#{employeeId}, #{courseId}, 'ENROLLED')")
    int insert(EmployeeCourse employeeCourse);

    /**
     * 根据员工ID和课程ID查询有效选课记录（过滤掉DROPPED）
     * 用于判断是否已选课
     */
    @Select("SELECT * FROM employee_course WHERE employee_id = #{employeeId} AND course_id = #{courseId} AND status != 'DROPPED' ORDER BY id DESC LIMIT 1")
    EmployeeCourse selectByCondition(EmployeeCourse employeeCourse);

    /**
     * 根据ID查询选课记录
     */
    @Select("SELECT * FROM employee_course WHERE id = #{id}")
    EmployeeCourse selectById(Integer id);

    /**
     * 删除选课记录（退课）
     */
    @Delete("DELETE FROM employee_course WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 更新选课状态
     * 状态：ENROLLED（已报名）、COMPLETED（已完成）、DROPPED（已退课）
     */
    @Update("UPDATE employee_course SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Integer id, @Param("status") String status);

    /**
     * 更新成绩
     */
    @Update("UPDATE employee_course SET score = #{score} WHERE id = #{id}")
    int updateScore(@Param("id") Integer id, @Param("score") java.math.BigDecimal score);

    /**
     * 查询所有选课记录（支持多条件查询，包含关联员工姓名）
     * 复杂查询，使用XML实现
     */
    List<EmployeeCourse> selectAll(EmployeeCourse employeeCourse);

    /**
     * 根据员工ID查询该员工的所有选课记录
     */
    @Select("SELECT * FROM employee_course WHERE employee_id = #{employeeId} ORDER BY enroll_time DESC")
    List<EmployeeCourse> selectByEmployeeId(Integer employeeId);

    /**
     * 根据课程ID查询选课该课程的所有员工
     */
    @Select("SELECT * FROM employee_course WHERE course_id = #{courseId} ORDER BY enroll_time DESC")
    List<EmployeeCourse> selectByCourseId(Integer courseId);

    /**
     * 统计某个课程的选课人数
     */
    @Select("SELECT COUNT(*) FROM employee_course WHERE course_id = #{courseId} AND status = 'ENROLLED'")
    int countByCourseId(Integer courseId);

    /**
     * 统计某个员工的选课总数
     */
    @Select("SELECT COUNT(*) FROM employee_course WHERE employee_id = #{employeeId} AND status != 'DROPPED'")
    int countByEmployeeId(Integer employeeId);

    /**
     * 查询员工已完成的课程
     */
    @Select("SELECT * FROM employee_course WHERE employee_id = #{employeeId} AND status = 'COMPLETED' ORDER BY enroll_time DESC")
    List<EmployeeCourse> selectCompletedByEmployeeId(Integer employeeId);

    // ==================== 新增方法（根据底层代码修改清单添加） ====================

    /**
     * 查询课程的选课记录（支持分页）
     * PageHelper会自动拦截并处理分页
     * @param courseId 课程ID
     * @return 选课记录列表
     */
    @Select("SELECT ec.*, e.name as employee_name, e.department " +
            "FROM employee_course ec " +
            "LEFT JOIN employee e ON ec.employee_id = e.id " +
            "WHERE ec.course_id = #{courseId} " +
            "ORDER BY ec.enroll_time DESC")
    List<EmployeeCourse> selectPageByCourseId(Integer courseId);

    /**
     * 查询员工的选课记录（支持分页）
     * PageHelper会自动拦截并处理分页
     * @param employeeId 员工ID
     * @return 选课记录列表
     */
    @Select("SELECT ec.*, c.name as course_name, c.teacher, c.location " +
            "FROM employee_course ec " +
            "LEFT JOIN course c ON ec.course_id = c.id " +
            "WHERE ec.employee_id = #{employeeId} " +
            "ORDER BY ec.enroll_time DESC")
    List<EmployeeCourse> selectPageByEmployeeId(Integer employeeId);

    /**
     * 查询所有选课记录(支持分页)
     * PageHelper会自动拦截并处理分页
     * @return 选课记录列表
     */
    @Select("SELECT ec.*, c.name as course_name, e.name as employee_name " +
            "FROM employee_course ec " +
            "LEFT JOIN course c ON ec.course_id = c.id " +
            "LEFT JOIN employee e ON ec.employee_id = e.id " +
            "ORDER BY ec.enroll_time DESC")
    List<EmployeeCourse> selectAllPage();

    /**
     * 按 employeeId 和/或 courseId 分页查询选课记录（AND 条件，两者均可选）
     * SQL 定义在 EmployeeCourseMapper.xml 中以支持动态 WHERE
     */
    List<EmployeeCourse> selectPageByCondition(
            @Param("employeeId") Integer employeeId,
            @Param("courseId") Integer courseId,
            @Param("status") String status,
            @Param("employeeName") String employeeName,
            @Param("name") String name,
            @Param("username") String username,
            @Param("courseNo") String courseNo);

    /**
     * 查询指定员工对指定课程的 DROPPED 记录（用于重选时复用，保证一员工一课程唯一记录）
     */
    @Select("SELECT * FROM employee_course WHERE employee_id = #{employeeId} AND course_id = #{courseId} AND status = 'DROPPED' ORDER BY id DESC LIMIT 1")
    EmployeeCourse selectDroppedByCourseAndEmployee(@Param("employeeId") Integer employeeId, @Param("courseId") Integer courseId);
}
