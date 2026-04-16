package com.example.service;

import com.example.entity.TrainingFile;
import com.example.exception.CustomException;
import com.example.mapper.TrainingFileMapper;
import com.example.service.TrainingCategoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

/**
 * 培训文件Service
 * Training File Service
 * 
 * 功能说明：
 * 1. 文件信息管理（增删改查）
 * 2. 文件下载统计
 * 3. 文件分类查询
 * 
 * 注意：本Service仅处理文件信息的数据库操作，
 * 实际文件的上传/下载由FileController处理
 */
@Service
public class TrainingFileService {

    @Resource
    private TrainingFileMapper trainingFileMapper;

    @Resource
    private TrainingCategoryService trainingCategoryService;

    // ==================== 基础CRUD ====================

    /**
     * 添加文件信息
     * @param trainingFile 文件对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void addFile(TrainingFile trainingFile) {
        // 参数验证
        if (trainingFile == null) {
            throw new CustomException("文件信息不能为空");
        }
        if (trainingFile.getTitle() == null || trainingFile.getTitle().trim().isEmpty()) {
            throw new CustomException("文件标题不能为空");
        }
        if (trainingFile.getFileName() == null || trainingFile.getFileName().trim().isEmpty()) {
            throw new CustomException("文件名称不能为空");
        }
        if (trainingFile.getFilePath() == null || trainingFile.getFilePath().trim().isEmpty()) {
            throw new CustomException("文件路径不能为空");
        }

        // 校验分类ID是否存在
        if (trainingFile.getCategoryId() != null) {
            trainingCategoryService.getCategoryById(trainingFile.getCategoryId());
        }

        // 检查标题是否已存在
        TrainingFile existing = trainingFileMapper.selectByTitle(trainingFile.getTitle());
        if (existing != null) {
            throw new CustomException("文件标题已存在");
        }

        // 插入数据库
        int result = trainingFileMapper.insert(trainingFile);
        if (result <= 0) {
            throw new CustomException("添加文件信息失败");
        }
    }

    /**
     * 删除文件信息
     * @param fileId 文件ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteFile(Integer fileId) {
        if (fileId == null) {
            throw new CustomException("文件ID不能为空");
        }

        // 检查文件是否存在
        TrainingFile file = trainingFileMapper.selectById(fileId);
        if (file == null) {
            throw new CustomException("文件不存在");
        }

        int result = trainingFileMapper.deleteById(fileId);
        if (result <= 0) {
            throw new CustomException("删除文件信息失败");
        }
    }

    /**
     * 批量查询文件信息（供批量删除时获取物理路径使用）
     * @param ids 文件ID列表
     * @return 文件对象列表
     */
    public List<TrainingFile> getFilesByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new CustomException("文件ID列表不能为空");
        }
        return ids.stream()
                .map(id -> {
                    TrainingFile f = trainingFileMapper.selectById(id);
                    if (f == null) throw new CustomException("文件不存在，id=" + id);
                    return f;
                })
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 批量删除文件数据库记录
     * @param ids 文件ID列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteFiles(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new CustomException("文件ID列表不能为空");
        }
        int result = trainingFileMapper.deleteByIds(ids);
        if (result <= 0) {
            throw new CustomException("批量删除文件信息失败");
        }
    }

    /**
     * 更新文件信息
     * @param trainingFile 文件对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateFile(TrainingFile trainingFile) {
        if (trainingFile == null || trainingFile.getId() == null) {
            throw new CustomException("文件ID不能为空");
        }

        // 检查文件是否存在
        TrainingFile existing = trainingFileMapper.selectById(trainingFile.getId());
        if (existing == null) {
            throw new CustomException("文件不存在");
        }

        // 如果修改了分类ID，校验新分类是否存在
        if (trainingFile.getCategoryId() != null && !trainingFile.getCategoryId().equals(existing.getCategoryId())) {
            trainingCategoryService.getCategoryById(trainingFile.getCategoryId());
        }

        // 如果修改了标题，检查标题是否重复
        if (trainingFile.getTitle() != null && !trainingFile.getTitle().equals(existing.getTitle())) {
            TrainingFile duplicate = trainingFileMapper.selectByTitle(trainingFile.getTitle());
            if (duplicate != null) {
                throw new CustomException("文件标题已存在");
            }
        }

        int result = trainingFileMapper.updateById(trainingFile);
        if (result <= 0) {
            throw new CustomException("更新文件信息失败");
        }
    }

    /**
     * 根据ID查询文件
     * @param fileId 文件ID
     * @return 文件对象
     */
    public TrainingFile getFileById(Integer fileId) {
        if (fileId == null) {
            throw new CustomException("文件ID不能为空");
        }

        TrainingFile file = trainingFileMapper.selectById(fileId);
        if (file == null) {
            throw new CustomException("文件不存在");
        }

        return file;
    }

    /**
     * 查询所有文件
     * @return 文件列表
     */
    public List<TrainingFile> getAllFiles() {
        return trainingFileMapper.selectAll();
    }

    // ==================== 查询功能 ====================

    /**
     * 多条件模糊查询文件列表
     * @param trainingFile 查询条件对象
     * @return 文件列表
     */
    public List<TrainingFile> searchFiles(TrainingFile trainingFile) {
        if (trainingFile == null) {
            return trainingFileMapper.selectAll();
        }
        return trainingFileMapper.selectList(trainingFile);
    }

    /**
     * 根据分类ID查询文件
     * @param categoryId 文件分类ID
     * @return 文件列表
     */
    public List<TrainingFile> getFilesByCategoryId(Integer categoryId) {
        if (categoryId == null) {
            throw new CustomException("文件分类ID不能为空");
        }
        return trainingFileMapper.selectByCategoryId(categoryId);
    }

    /**
     * 根据上传者ID查询文件
     * @param uploaderId 上传者ID
     * @return 文件列表
     */
    public List<TrainingFile> getFilesByUploader(Integer uploaderId) {
        if (uploaderId == null) {
            throw new CustomException("上传者ID不能为空");
        }
        return trainingFileMapper.selectByUploaderId(uploaderId);
    }

    /**
     * 查询热门文件
     * @param limit 数量限制
     * @return 文件列表
     */
    public List<TrainingFile> getPopularFiles(Integer limit) {
        if (limit == null || limit <= 0) {
            limit = 10;
        }
        return trainingFileMapper.selectPopularFiles(limit);
    }

    /**
     * 查询最新上传的文件
     * @param limit 数量限制
     * @return 文件列表
     */
    public List<TrainingFile> getRecentFiles(Integer limit) {
        if (limit == null || limit <= 0) {
            limit = 10;
        }
        return trainingFileMapper.selectRecentFiles(limit);
    }

    /**
     * 获取所有文件分类
     * @return 分类列表
     */
    public List<String> getAllCategories() {
        return trainingFileMapper.selectAllCategories();
    }

    // ==================== 统计功能 ====================

    /**
     * 增加下载次数
     * @param fileId 文件ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void incrementDownloadCount(Integer fileId) {
        if (fileId == null) {
            throw new CustomException("文件ID不能为空");
        }

        // 检查文件是否存在
        TrainingFile file = trainingFileMapper.selectById(fileId);
        if (file == null) {
            throw new CustomException("文件不存在");
        }

        int result = trainingFileMapper.incrementDownloadCount(fileId);
        if (result <= 0) {
            throw new CustomException("更新下载次数失败");
        }
    }

    /**
     * 统计文件总数
     * @return 文件总数
     */
    public int countAllFiles() {
        return trainingFileMapper.countAll();
    }

    /**
     * 统计某分类的文件数
     * @param categoryId 文件分类ID
     * @return 文件数量
     */
    public int countFilesByCategoryId(Integer categoryId) {
        if (categoryId == null) {
            throw new CustomException("文件分类ID不能为空");
        }
        return trainingFileMapper.countByCategoryId(categoryId);
    }

    // ==================== 新增方法 ====================

    /**
     * 分页查询文件
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param condition 查询条件
     * @return 分页结果
     */
    public com.github.pagehelper.PageInfo<TrainingFile> selectPage(Integer pageNum, Integer pageSize,
                                                                    TrainingFile condition, String sortBy, String sortOrder) {
        String orderBy = com.example.utils.SortHelper.buildOrderBy(sortBy, sortOrder,
                com.example.utils.SortHelper.TRAINING_FILE_SORT_FIELDS, "create_time DESC");
        com.github.pagehelper.PageHelper.startPage(pageNum, pageSize, orderBy);
        if (condition == null) {
            condition = new TrainingFile();
        }
        List<TrainingFile> list = trainingFileMapper.selectList(condition);
        return com.github.pagehelper.PageInfo.of(list);
    }

    /**
     * 更新文件信息（不包括文件路径）
     * @param file 文件对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateFileInfo(TrainingFile file) {
        updateFile(file);
    }

    /**
     * 分类统计
     * @return 统计结果列表
     */
    public List<java.util.Map<String, Object>> getCategoryStats() {
        return trainingFileMapper.getCategoryStats();
    }
}
