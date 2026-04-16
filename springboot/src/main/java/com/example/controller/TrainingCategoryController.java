package com.example.controller;

import com.example.entity.TrainingCategory;
import com.example.service.TrainingCategoryService;
import com.example.utils.Result;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

/**
 * 培训文件类别 Controller
 * 提供类别的 CRUD 功能，重命名时级联更新 training_file.category
 *
 * 接口（RESTful）：
 *   GET    /api/training-category         获取所有类别（全员可见）
 *   POST   /api/training-category         新建类别（ADMIN/SUPER_ADMIN）
 *   PUT    /api/training-category/{id}    更新类别（ADMIN/SUPER_ADMIN，支持重命名级联）
 *   DELETE /api/training-category/{id}    删除类别（ADMIN/SUPER_ADMIN，有文件时拒绝）
 */
@RestController
@RequestMapping("/api/training-category")
public class TrainingCategoryController {

    @Resource
    private TrainingCategoryService trainingCategoryService;

    /**
     * 获取所有类别列表
     * GET /api/category
     * 权限: ALL（全员认证后均可访问）
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping
    public Result<List<TrainingCategory>> list() {
        return Result.success(trainingCategoryService.getAllCategories());
    }

    /**
     * 新建类别
     * POST /api/category
     * 权限: ADMIN / SUPER_ADMIN
     * Body (JSON): { "name": "xxx", "description": "...", "sortOrder": 0 }
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping
    public Result<TrainingCategory> add(@RequestBody TrainingCategory category) {
        trainingCategoryService.addCategory(category);
        return Result.success("新建类别成功", category);
    }

    /**
     * 更新类别（支持重命名，重命名时自动级联更新所有关联文件的 category 字段）
     * PUT /api/category/{id}
     * 权限: ADMIN / SUPER_ADMIN
     * Body (JSON): { "name": "新名称", "description": "...", "sortOrder": 1 }
     *   — 任意字段均为可选，未传则保留原值
     *   — description 传空字符串则清空该字段
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/{id}")
    public Result<String> update(@PathVariable Integer id, @RequestBody TrainingCategory updates) {
        trainingCategoryService.updateCategory(id, updates);
        return Result.success("更新类别成功");
    }

    /**
     * 删除类别
     * DELETE /api/category/{id}
     * 权限: ADMIN / SUPER_ADMIN
     * 若该类别下仍有文件，返回 500 并提示文件数量，拒绝删除
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable Integer id) {
        trainingCategoryService.deleteCategory(id);
        return Result.success("删除类别成功");
    }
}
