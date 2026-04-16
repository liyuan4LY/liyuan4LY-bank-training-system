package com.example.mapper;

import com.example.entity.Admin;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 管理员Mapper接口
 * Administrator Mapper Interface
 * 
 * 功能说明：
 * 1. 管理员的增删改查
 * 2. 管理员登录验证
 * 3. 超级管理员管理普通管理员
 * 4. 管理员状态管理
 */
@Mapper
public interface AdminMapper {

    // ==================== 基础增删改查 ====================

    /**
     * 根据用户名查询管理员
     * @param username 用户名（工号）
     * @return 管理员对象
     */
    @Select("SELECT * FROM admin WHERE username = #{username}")
    Admin selectByUsername(@Param("username") String username);

    /**
     * 根据ID查询管理员
     * @param id 管理员ID
     * @return 管理员对象
     */
    @Select("SELECT * FROM admin WHERE id = #{id}")
    Admin selectById(@Param("id") Integer id);

    /**
     * 插入管理员
     * @param admin 管理员对象
     * @return 受影响的行数
     */
    @Insert("INSERT INTO admin (username, password, name, phone, email, avatar, role, is_super, status) " +
            "VALUES (#{username}, #{password}, #{name}, #{phone}, #{email}, #{avatar}, #{role}, #{isSuper}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Admin admin);

    /**
     * 根据ID更新管理员信息（动态SQL，仅更新非空字段）
     * @param admin 管理员对象
     * @return 受影响的行数
     */
    int updateById(Admin admin);

    /**
     * 根据ID更新管理员密码
     * @param id 管理员ID
     * @param password 新密码
     * @return 受影响的行数
     */
    @Update("UPDATE admin SET password = #{password} WHERE id = #{id}")
    int updatePassword(@Param("id") Integer id, @Param("password") String password);

    /**
     * 根据ID删除管理员
     * @param id 管理员ID
     * @return 受影响的行数
     */
    @Delete("DELETE FROM admin WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);

    // ==================== 超级管理员功能 ====================

    /**
     * 查询所有管理员（支持按 name、username、status 筛选）
     * @param name     姓名（模糊查询，可为null）
     * @param username 用户名（模糊查询，可为null）
     * @param status   状态（可为null）
     * @return 管理员列表
     */
    List<Admin> selectAllAdmins(@Param("name") String name, @Param("username") String username, @Param("status") String status, @Param("isSuper") Integer isSuper);

    /**
     * 统计管理员总数
     * @param name 姓名（模糊查询，可为null）
     * @param status 状态（可为null）
     * @return 管理员总数
     */
    int countAllAdmins(@Param("name") String name, @Param("username") String username, @Param("status") String status, @Param("isSuper") Integer isSuper);

    /**
     * 更新管理员状态（ACTIVE/INACTIVE）
     * @param id 管理员ID
     * @param status 状态
     * @return 受影响的行数
     */
    @Update("UPDATE admin SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Integer id, @Param("status") String status);

    /**
     * 检查用户名是否已存在
     * @param username 用户名
     * @return 存在返回1，不存在返回0
     */
    @Select("SELECT COUNT(*) FROM admin WHERE username = #{username}")
    int checkUsernameExists(@Param("username") String username);

    /**
     * 查询超级管理员数量
     * @return 超级管理员数量
     */
    @Select("SELECT COUNT(*) FROM admin WHERE is_super = 1")
    int countSuperAdmins();

    /**
     * 查询活跃超级管理员数量（status=ACTIVE）
     * @return 活跃超级管理员数量
     */
    @Select("SELECT COUNT(*) FROM admin WHERE is_super = 1 AND status = 'ACTIVE'")
    int countActiveSuperAdmins();
}

