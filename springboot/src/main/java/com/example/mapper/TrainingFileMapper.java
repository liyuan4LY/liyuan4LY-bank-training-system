package com.example.mapper;

import com.example.entity.TrainingFile;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 培训文件数据访问接口
 * 对应数据库表：training_file
 */
@Mapper
public interface TrainingFileMapper {

    /**
     * 根据ID查询文件（JOIN分类表和管理员表）
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "WHERE tf.id = #{id}")
    TrainingFile selectById(Integer id);

    /**
     * 根据文件标题查询
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "WHERE tf.title = #{title}")
    TrainingFile selectByTitle(String title);

    /**
     * 新增文件记录（使用 category_id，不再存储 uploader_name）
     */
    @Insert("INSERT INTO training_file (title, file_name, file_path, file_type, file_size, category_id, " +
            "description, uploader_id, download_count) " +
            "VALUES (#{title}, #{fileName}, #{filePath}, #{fileType}, #{fileSize}, #{categoryId}, " +
            "#{description}, #{uploaderId}, IFNULL(#{downloadCount}, 0))")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TrainingFile trainingFile);

    /**
     * 删除文件记录
     */
    @Delete("DELETE FROM training_file WHERE id = #{id}")
    int deleteById(Integer id);

    /**
     * 批量删除文件记录
     */
    @Delete("<script>DELETE FROM training_file WHERE id IN <foreach collection='list' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteByIds(List<Integer> ids);

    /**
     * 更新文件信息（使用 category_id）
     */
    @Update("UPDATE training_file SET title = #{title}, file_name = #{fileName}, file_path = #{filePath}, " +
            "file_type = #{fileType}, file_size = #{fileSize}, category_id = #{categoryId}, " +
            "description = #{description} WHERE id = #{id}")
    int updateById(TrainingFile trainingFile);

    /**
     * 查询文件列表（支持多条件模糊查询，通过 JOIN 获取分类名和上传者名）
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "WHERE IFNULL(tf.title, '') LIKE CONCAT('%', IFNULL(#{title}, ''), '%') " +
            "AND IFNULL(tc.name, '') LIKE CONCAT('%', IFNULL(#{category}, ''), '%') " +
            "AND IFNULL(tf.file_type, '') LIKE CONCAT('%', IFNULL(#{fileType}, ''), '%') " +
            "AND IFNULL(a.name, '') LIKE CONCAT('%', IFNULL(#{uploaderName}, ''), '%') " +
            "ORDER BY tf.create_time DESC")
    List<TrainingFile> selectList(TrainingFile trainingFile);

    /**
     * 查询所有文件
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "ORDER BY tf.create_time DESC")
    List<TrainingFile> selectAll();

    /**
     * 增加下载次数
     */
    @Update("UPDATE training_file SET download_count = download_count + 1 WHERE id = #{id}")
    int incrementDownloadCount(Integer id);

    /**
     * 根据分类ID查询文件
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "WHERE tf.category_id = #{categoryId} ORDER BY tf.create_time DESC")
    List<TrainingFile> selectByCategoryId(Integer categoryId);

    /**
     * 根据上传者ID查询文件
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "WHERE tf.uploader_id = #{uploaderId} ORDER BY tf.create_time DESC")
    List<TrainingFile> selectByUploaderId(Integer uploaderId);

    /**
     * 查询热门文件（按下载次数排序）
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "ORDER BY tf.download_count DESC LIMIT #{limit}")
    List<TrainingFile> selectPopularFiles(Integer limit);

    /**
     * 查询最新上传的文件
     */
    @Select("SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "ORDER BY tf.create_time DESC LIMIT #{limit}")
    List<TrainingFile> selectRecentFiles(Integer limit);

    /**
     * 统计文件总数
     */
    @Select("SELECT COUNT(*) FROM training_file")
    int countAll();

    /**
     * 统计某分类的文件数
     */
    @Select("SELECT COUNT(*) FROM training_file WHERE category_id = #{categoryId}")
    int countByCategoryId(Integer categoryId);

    /**
     * 获取所有文件分类（从 training_category 表获取）
     */
    @Select("SELECT name FROM training_category ORDER BY sort_order")
    List<String> selectAllCategories();

    // ==================== 新增方法 ====================

    /**
     * 按分类统计文件数和总下载量（LEFT JOIN training_category，保证0文件的分类也包含在内）
     */
    @Select("SELECT tc.name AS category, COUNT(tf.id) AS fileCount, COALESCE(SUM(tf.download_count), 0) AS totalDownloads " +
            "FROM training_category tc " +
            "LEFT JOIN training_file tf ON tc.id = tf.category_id " +
            "GROUP BY tc.id, tc.name " +
            "ORDER BY fileCount DESC")
    List<java.util.Map<String, Object>> getCategoryStats();

    /**
     * 多条件筛选 + 可选排序（供 7.3 分页查询使用）
     * sortBy: "downloadCount" → 按下载次数降序; null 或其他值 → 按上传时间降序
     * 修复了原 selectList 中 title 为 null 时导致无结果的问题
     */
    @Select("<script>" +
            "SELECT tf.*, tc.name AS category, a.name AS uploader_name " +
            "FROM training_file tf " +
            "LEFT JOIN training_category tc ON tf.category_id = tc.id " +
            "LEFT JOIN admin a ON tf.uploader_id = a.id " +
            "WHERE IFNULL(tf.title, '') LIKE CONCAT('%', IFNULL(#{condition.title}, ''), '%') " +
            "AND IFNULL(tc.name, '') LIKE CONCAT('%', IFNULL(#{condition.category}, ''), '%') " +
            "AND IFNULL(tf.file_type, '') LIKE CONCAT('%', IFNULL(#{condition.fileType}, ''), '%') " +
            "AND IFNULL(a.name, '') LIKE CONCAT('%', IFNULL(#{condition.uploaderName}, ''), '%') " +
            "<choose>" +
            "<when test='sortBy != null and sortBy == \"downloadCount\"'>ORDER BY tf.download_count DESC</when>" +
            "<otherwise>ORDER BY tf.create_time DESC</otherwise>" +
            "</choose>" +
            "</script>")
    List<TrainingFile> selectListSorted(@Param("condition") TrainingFile condition, @Param("sortBy") String sortBy);
}
