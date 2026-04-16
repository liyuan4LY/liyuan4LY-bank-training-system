package com.example.mapper;

import com.example.entity.Employee;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 员工数据访问接口
 * 对应数据库表：employee
 */
@Mapper
public interface EmployeeMapper {

    /**
     * 根据工号查询员工
     * 用于登录验证
     */
    @Select("SELECT * FROM employee WHERE username = #{username}")
    Employee selectByUsername(String username);

    /**
     * 根据ID查询员工
     */
    @Select("SELECT * FROM employee WHERE id = #{id}")
    Employee selectById(Integer id);

    /**
     * 新增员工
     * useGeneratedKeys=true 使 MyBatis 在插入后将自增主键回填到 employee.id
     */
    @Options(useGeneratedKeys = true, keyProperty = "id")
    @Insert("INSERT INTO employee (username, password, name, phone, email, sex, birth, avatar, " +
            "department, position, hire_date, role, status) " +
            "VALUES (#{username}, #{password}, #{name}, #{phone}, #{email}, #{sex}, #{birth}, #{avatar}, " +
            "#{department}, #{position}, #{hireDate}, #{role}, #{status})")
    int insert(Employee employee);

    /**
     * 删除员工
     */
    @Delete("DELETE FROM employee WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 修改员工信息（动态更新，只更新非null字段）
     */
    @Update("<script>" +
            "UPDATE employee" +
            "<set>" +
            "  <if test='name != null'>name = #{name},</if>" +
            "  <if test='phone != null'>phone = #{phone},</if>" +
            "  <if test='email != null'>email = #{email},</if>" +
            "  <if test='sex != null'>sex = #{sex},</if>" +
            "  <if test='birth != null'>birth = #{birth},</if>" +
            "  <if test='avatar != null'>avatar = #{avatar},</if>" +
            "  <if test='department != null'>department = #{department},</if>" +
            "  <if test='position != null'>position = #{position},</if>" +
            "  <if test='hireDate != null'>hire_date = #{hireDate},</if>" +
            "  <if test='status != null'>status = #{status},</if>" +
            "</set>" +
            "WHERE id = #{id}" +
            "</script>")
    int updateById(Employee employee);

    /**
     * 查询员工列表（支持分页与全量模式共用）
     */
    @Select("<script>" +
            "SELECT * FROM employee" +
            "<where>" +
            "  <if test='employee != null and employee.username != null and employee.username != \"\"'>" +
            "    AND username LIKE CONCAT('%', #{employee.username}, '%')" +
            "  </if>" +
            "  <if test='employee != null and employee.name != null and employee.name != \"\"'>" +
            "    AND name LIKE CONCAT('%', #{employee.name}, '%')" +
            "  </if>" +
            "  <if test='employee != null and employee.department != null and employee.department != \"\"'>" +
            "    AND department LIKE CONCAT('%', #{employee.department}, '%')" +
            "  </if>" +
            "  <if test='employee != null and employee.position != null and employee.position != \"\"'>" +
            "    AND position LIKE CONCAT('%', #{employee.position}, '%')" +
            "  </if>" +
            "  <if test='employee != null and employee.status != null and employee.status != \"\"'>" +
            "    AND status = #{employee.status}" +
            "  </if>" +
            "  <if test='employee != null and employee.phone != null and employee.phone != \"\"'>" +
            "    AND phone LIKE CONCAT('%', #{employee.phone}, '%')" +
            "  </if>" +
            "</where>" +
            "ORDER BY id DESC" +
            "</script>")
    List<Employee> selectByCondition(@Param("employee") Employee employee);

    /**
     * 更新员工密码
     * 用于修改密码、重置密码功能
     */
    @Update("UPDATE employee SET password = #{password} WHERE id = #{id}")
    int updatePassword(Employee employee);

    /**
     * 统计员工总数
     */
    @Select("SELECT COUNT(*) FROM employee WHERE role = 'EMPLOYEE'")
    int countAll();

    /**
     * 多条件小计员工数（department/position/sex/status 均可选，不传则不过滤）
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM employee WHERE role = 'EMPLOYEE'" +
            "  <if test='department != null'> AND department = #{department}</if>" +
            "  <if test='position != null'> AND position = #{position}</if>" +
            "  <if test='sex != null'> AND sex = #{sex}</if>" +
            "  <if test='status != null'> AND status = #{status}</if>" +
            "</script>")
    int countByCondition(@Param("department") String department, @Param("position") String position,
                         @Param("sex") String sex, @Param("status") String status);

    /**
     * 查询所有在职员工
     */
    @Select("SELECT * FROM employee WHERE status = 'ACTIVE' ORDER BY id DESC")
    List<Employee> selectActiveEmployees();

}
