package com.example.mapper;

import com.example.entity.Course;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 培训课程数据访问接口
 * 对应数据库表：course
 */
@Mapper
public interface CourseMapper {

    /**
     * 根据ID查询课程
     */
    @Select("SELECT * FROM course WHERE id = #{id}")
    Course selectById(Integer id);

    /**
     * 查询所有课程（支持多条件模糊查询及排序）
     * SQL 定义在 CourseMapper.xml 中以支持动态 ORDER BY
     */
    List<Course> selectAll(@Param("c") Course course, @Param("sortBy") String sortBy);

    /**
     * 新增课程
     * 包含新增字段：location、start_date、end_date、capacity、enrolled、status
     * @Options 使 MyBatis 回填自增主键到 course.id
     */
    @Insert("INSERT INTO course(name, no, description, times, teacher, location, start_date, end_date, " +
            "capacity, enrolled, status) " +
            "VALUES(#{name}, #{no}, #{description}, #{times}, #{teacher}, #{location}, #{startDate}, " +
            "#{endDate}, #{capacity}, IFNULL(#{enrolled}, 0), IFNULL(#{status}, 'ACTIVE'))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Course course);

    /**
     * 批量删除课程
     * SQL 定义在 CourseMapper.xml 中以支持 <foreach>
     */
    void deleteByIds(@Param("ids") List<Integer> ids);

    /**
     * 更新课程信息（动态SQL，只更新非null字段）
     * SQL 定义在 CourseMapper.xml 中，避免静态SQL覆盖未传入的字段为null
     */
    int updateById(Course course);

    /**
     * 更新课程已报名人数
     * 用于选课、退课时更新
     */
    @Update("UPDATE course SET enrolled = #{enrolled} WHERE id = #{id}")
    int updateEnrolled(@Param("id") Integer id, @Param("enrolled") Integer enrolled);

    /**
     * 课程报名人数+1
     */
    @Update("UPDATE course SET enrolled = enrolled + 1 WHERE id = #{id}")
    int incrementEnrolled(Integer id);

    /**
     * 课程报名人数-1
     */
    @Update("UPDATE course SET enrolled = enrolled - 1 WHERE id = #{id} AND enrolled > 0")
    int decrementEnrolled(Integer id);

    /**
     * 查询所有可用课程（状态为ACTIVE）
     */
    @Select("SELECT * FROM course WHERE status = 'ACTIVE' ORDER BY start_date DESC")
    List<Course> selectActiveCourses();

    /**
     * 查询即将开始的课程（未来30天内）
     */
    @Select("SELECT * FROM course WHERE status = 'ACTIVE' " +
            "AND start_date >= CURDATE() " +
            "AND start_date <= DATE_ADD(CURDATE(), INTERVAL 30 DAY) " +
            "ORDER BY start_date ASC")
    List<Course> selectUpcomingCourses();

    /**
     * 查询还有名额的课程
     */
    @Select("SELECT * FROM course WHERE status = 'ACTIVE' " +
            "AND (capacity IS NULL OR enrolled < capacity) " +
            "ORDER BY start_date DESC")
    List<Course> selectAvailableCourses();

    /**
     * 根据课程编号查询
     */
    @Select("SELECT * FROM course WHERE no = #{no}")
    Course selectByNo(String no);

    /**
     * 统计课程总数
     */
    @Select("SELECT COUNT(*) FROM course WHERE status = 'ACTIVE'")
    int countActiveCourses();

    /**
     * 批量停用已开始的课程
     * 将 start_date <= CURDATE() 且 status = 'ACTIVE' 的课程改为 INACTIVE
     *
     * @return 受影响的行数
     */
    @Update("UPDATE course SET status = 'INACTIVE' WHERE status = 'ACTIVE' AND start_date <= CURDATE()")
    int deactivateExpiredCourses();

}

