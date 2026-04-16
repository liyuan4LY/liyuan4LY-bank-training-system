package com.example.mapper;

import com.example.entity.TrainingCategory;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 培训文件类别数据访问接口
 * 对应数据库表：training_category
 */
@Mapper
public interface TrainingCategoryMapper {

    /** 查询所有类别，按 sort_order 升序排列 */
    @Select("SELECT * FROM training_category ORDER BY sort_order ASC, id ASC")
    List<TrainingCategory> selectAll();

    /** 根据ID查询 */
    @Select("SELECT * FROM training_category WHERE id = #{id}")
    TrainingCategory selectById(Integer id);

    /** 根据名称查询（用于唯一性校验） */
    @Select("SELECT * FROM training_category WHERE name = #{name}")
    TrainingCategory selectByName(String name);

    /** 新增类别 */
    @Insert("INSERT INTO training_category (name, description, sort_order) " +
            "VALUES (#{name}, #{description}, #{sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TrainingCategory category);

    /** 更新类别（名称、描述、排序权重） */
    @Update("UPDATE training_category SET name = #{name}, description = #{description}, " +
            "sort_order = #{sortOrder} WHERE id = #{id}")
    int updateById(TrainingCategory category);

    /** 删除类别 */
    @Delete("DELETE FROM training_category WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 级联更新 training_file.category（重命名类别时使用）
     * 将所有使用旧类别名的文件更新为新类别名
     */
    @Update("UPDATE training_file SET category = #{newName} WHERE category = #{oldName}")
    int updateFilesCategory(@Param("oldName") String oldName, @Param("newName") String newName);
}
