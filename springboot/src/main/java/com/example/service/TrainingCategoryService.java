package com.example.service;

import com.example.entity.TrainingCategory;
import com.example.exception.CustomException;
import com.example.mapper.TrainingCategoryMapper;
import com.example.mapper.TrainingFileMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

/**
 * 培训文件类别 Service
 */
@Service
public class TrainingCategoryService {

    @Resource
    private TrainingCategoryMapper trainingCategoryMapper;

    @Resource
    private TrainingFileMapper trainingFileMapper;

    /** 获取所有类别列表 */
    public List<TrainingCategory> getAllCategories() {
        return trainingCategoryMapper.selectAll();
    }

    /** 根据ID查询，不存在则抛异常 */
    public TrainingCategory getCategoryById(Integer id) {
        if (id == null) {
            throw new CustomException("类别ID不能为空");
        }
        TrainingCategory category = trainingCategoryMapper.selectById(id);
        if (category == null) {
            throw new CustomException("类别不存在");
        }
        return category;
    }

    /** 根据名称校验类别是否存在（供 TrainingFileService 使用） */
    public boolean existsByName(String name) {
        return trainingCategoryMapper.selectByName(name) != null;
    }

    /** 新建类别 */
    @Transactional(rollbackFor = Exception.class)
    public void addCategory(TrainingCategory category) {
        if (category == null || category.getName() == null || category.getName().trim().isEmpty()) {
            throw new CustomException("类别名称不能为空");
        }
        category.setName(category.getName().trim());
        if (trainingCategoryMapper.selectByName(category.getName()) != null) {
            throw new CustomException("类别名称已存在");
        }
        if (category.getSortOrder() == null) {
            category.setSortOrder(0);
        }
        int result = trainingCategoryMapper.insert(category);
        if (result <= 0) {
            throw new CustomException("新建类别失败");
        }
    }

    /**
     * 更新类别信息
     * 若修改了 name，会级联更新 training_file.category
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(Integer id, TrainingCategory updates) {
        TrainingCategory existing = getCategoryById(id);
        String oldName = existing.getName();

        if (updates.getName() != null && !updates.getName().trim().isEmpty()) {
            String newName = updates.getName().trim();
            if (!newName.equals(oldName)) {
                if (trainingCategoryMapper.selectByName(newName) != null) {
                    throw new CustomException("类别名称已存在");
                }
                existing.setName(newName);
                // 级联更新关联文件的 category 字段
                trainingCategoryMapper.updateFilesCategory(oldName, newName);
            }
        }
        if (updates.getDescription() != null) {
            existing.setDescription(updates.getDescription().trim().isEmpty()
                    ? null : updates.getDescription().trim());
        }
        if (updates.getSortOrder() != null) {
            existing.setSortOrder(updates.getSortOrder());
        }

        int result = trainingCategoryMapper.updateById(existing);
        if (result <= 0) {
            throw new CustomException("更新类别失败");
        }
    }

    /**
     * 删除类别
     * 如果该类别下仍有文件，拒绝删除并提示文件数量
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Integer id) {
        TrainingCategory category = getCategoryById(id);
        int fileCount = trainingFileMapper.countByCategoryId(id);
        if (fileCount > 0) {
            throw new CustomException("该类别下有 " + fileCount + " 个文件，请先移动文件后再删除");
        }
        int result = trainingCategoryMapper.deleteById(id);
        if (result <= 0) {
            throw new CustomException("删除类别失败");
        }
    }
}
