package com.example.controller;

import com.example.dto.BatchDeleteRequest;
import com.example.entity.SecurityUser;
import com.example.entity.TrainingFile;
import com.example.exception.CustomException;
import com.example.service.TrainingFileService;
import com.example.utils.Result;
import org.springframework.security.core.context.SecurityContextHolder;
import com.github.pagehelper.PageInfo;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.io.File;
import java.util.Date;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * 培训文件Controller
 * Training File Controller
 *
 * 功能：
 * 1. 文件上传（保存到服务器并记录到数据库）
 * 2. 文件下载（从服务器读取并返回）
 * 3. 文件删除（删除服务器文件和数据库记录）
 * 4. 文件信息管理（增删改查）
 * 5. 文件分类查询
 * 6. 文件统计功能
 */
@Validated
@RestController
@RequestMapping("/api/file")
public class TrainingFileController {

    @javax.annotation.Resource
    private TrainingFileService trainingFileService;

    // 文件存储根目录，从 application.yml 的 file.upload-dir 读取
    @Value("${file.upload-dir:files/}")
    private String uploadDir;

    // ==================== 文件上传下载 ====================

    /**
     * 上传文件
     * POST /api/file/upload
     * 权限: ADMIN
     *
     * @param file 文件
     * @param title 文件标题
     * @param categoryId 文件分类ID
     * @param description 文件描述(可选)
     * @return 上传成功的文件信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PostMapping("/upload")
    public Result<TrainingFile> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam("categoryId") Integer categoryId,
            @RequestParam(value = "description", required = false) String description) {

        // 从 JWT Token 中提取当前登录管理员的 ID 和姓名，防止伪造上传者身份
        SecurityUser currentUser = (SecurityUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Integer uploaderId = currentUser.getUserId();

        // 参数验证
        if (file.isEmpty()) {
            return Result.error("文件不能为空");
        }
        if (title == null || title.trim().isEmpty()) {
            return Result.error("文件标题不能为空");
        }
        if (categoryId == null) {
            return Result.error("文件分类ID不能为空");
        }

        try {
            // 获取原始文件名
            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null || originalFilename.isEmpty()) {
                return Result.error("文件名不能为空");
            }

            // 生成唯一文件名（时间戳_原文件名）
            String timestamp = String.valueOf(System.currentTimeMillis());
            String savedFilename = timestamp + "_" + originalFilename;

            // 确保上传目录存在
            File uploadDirFile = new File(uploadDir);
            if (!uploadDirFile.exists()) {
                uploadDirFile.mkdirs();
            }

            // 保存文件到服务器
            File destFile = new File(uploadDir + savedFilename);
            file.transferTo(destFile.getAbsoluteFile());

            // 获取文件类型和大小
            String fileType = getFileExtension(originalFilename);
            long fileSize = file.getSize();

            // 创建数据库记录
            TrainingFile trainingFile = new TrainingFile();
            trainingFile.setTitle(title);
            trainingFile.setFileName(originalFilename);
            trainingFile.setFilePath(uploadDir + savedFilename);
            trainingFile.setFileType(fileType);
            trainingFile.setFileSize(fileSize);
            trainingFile.setCategoryId(categoryId);
            trainingFile.setDescription(description);
            trainingFile.setUploaderId(uploaderId);
            trainingFile.setDownloadCount(0);
            // 手动设置时间，避免 MyBatis INSERT 后 Java 对象中时间字段仍为 null
            Date now = new Date();
            trainingFile.setCreateTime(now);
            trainingFile.setUpdateTime(now);

            // 保存到数据库
            trainingFileService.addFile(trainingFile);

            return Result.success("文件上传成功", trainingFile);

        } catch (IOException e) {
            e.printStackTrace();
            return Result.error("文件保存失败: " + e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("上传失败: " + e.getMessage());
        }
    }

    /**
     * 下载文件
     * GET /api/file/download/{id}
     * 权限: ALL
     *
     * @param id 文件ID
     * @return 文件流
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Integer id) {
        try {
            // 从数据库获取文件信息
            TrainingFile trainingFile = trainingFileService.getFileById(id);

            // 读取文件
            Path filePath = Paths.get(trainingFile.getFilePath()).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists()) {
                throw new CustomException("文件不存在");
            }

            // 更新下载次数
            trainingFileService.incrementDownloadCount(id);

            // 设置响应头
            String filename = trainingFile.getFileName();
            String encodedFilename = java.net.URLEncoder.encode(filename, "UTF-8").replaceAll("\\+", "%20");

            // filename* 遵循 RFC 5987，现代浏览器优先读取此字段，可正确显示中文文件名
            // filename 使用 URL 编码作为 fallback，供不支持 filename* 的旧客户端使用
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + encodedFilename + "\"; filename*=UTF-8''" + encodedFilename)
                    .body(resource);

        } catch (MalformedURLException e) {
            throw new CustomException("文件路径错误: " + e.getMessage());
        } catch (UnsupportedEncodingException e) {
            throw new CustomException("文件名编码失败: " + e.getMessage());
        }
    }

    // ==================== 文件信息管理 ====================

    /**
     * 查询所有文件列表（不分页）
     * GET /api/file/list
     * 权限: ALL
     *
     * @return 全部文件列表，按 create_time DESC 排序
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/list")
    public Result<List<TrainingFile>> selectAll() {
        List<TrainingFile> list = trainingFileService.getAllFiles();
        return Result.success(list);
    }

    /**
     * 分页查询文件列表
     * GET /api/file/page
     * 权限: ALL
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param condition 查询条件对象
     * @return 分页数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/page")
    public Result<PageInfo<TrainingFile>> selectPage(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum必须大于等于1") Integer pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize必须大于等于1") @Max(value = 200, message = "pageSize不能超过200") Integer pageSize,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder,
            TrainingFile condition) {
        PageInfo<TrainingFile> pageInfo = trainingFileService.selectPage(pageNum, pageSize, condition, sortBy, sortOrder);
        return Result.success(pageInfo);
    }

    /**
     * 根据ID查询文件信息
     * GET /api/file/{id}
     * 权限: ALL
     *
     * @param id 文件ID
     * @return 文件信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/{id}")
    public Result<TrainingFile> selectById(@PathVariable Integer id) {
        TrainingFile trainingFile = trainingFileService.getFileById(id);
        return Result.success(trainingFile);
    }

    /**
     * 更新文件信息（可选替换物理文件）
     * PUT /api/file/update
     * 权限: ADMIN
     * Content-Type: multipart/form-data
     *
     * @param id          文件ID（必填）
     * @param file        新文件（可选，提供则替换物理文件）
     * @param title       新标题（可选）
     * @param categoryId  新分类ID（可选）
     * @param description 新描述（可选，传空字符串则清空该字段）
     * @return 成功信息
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @PutMapping("/update")
    public Result<String> updateFileInfo(
            @RequestParam("id") Integer id,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "categoryId", required = false) Integer categoryId,
            @RequestParam(value = "description", required = false) String description) {
        try {
            // 加载现有记录
            TrainingFile existing = trainingFileService.getFileById(id);

            // 将可选字段合并到现有对象（未传的字段保持原值）
            if (title != null && !title.trim().isEmpty()) {
                existing.setTitle(title.trim());
            }
            if (categoryId != null) {
                existing.setCategoryId(categoryId);
            }
            if (description != null) {
                // 传空字符串表示清空该字段
                existing.setDescription(description.trim().isEmpty() ? null : description.trim());
            }

            // 如果提供了新文件，替换物理文件
            if (file != null && !file.isEmpty()) {
                String originalFilename = file.getOriginalFilename();
                if (originalFilename == null || originalFilename.isEmpty()) {
                    return Result.error("文件名不能为空");
                }
                // 删除旧物理文件
                Files.deleteIfExists(Paths.get(existing.getFilePath()));
                // 保存新文件
                String savedFilename = System.currentTimeMillis() + "_" + originalFilename;
                File destFile = new File(uploadDir + savedFilename);
                destFile.getParentFile().mkdirs();
                file.transferTo(destFile.getAbsoluteFile());
                // 更新文件相关字段
                existing.setFileName(originalFilename);
                existing.setFilePath(uploadDir + savedFilename);
                existing.setFileType(getFileExtension(originalFilename));
                existing.setFileSize(file.getSize());
            }

            trainingFileService.updateFileInfo(existing);
            return Result.success("文件信息更新成功");

        } catch (IOException e) {
            return Result.error("文件替换失败: " + e.getMessage());
        } catch (Exception e) {
            return Result.error("更新失败: " + e.getMessage());
        }
    }

    /**
     * 删除文件（支持单条与批量，同时删除物理文件和数据库记录）
     * DELETE /api/file/batch
     * 权限: ADMIN / SUPER_ADMIN
     * Body: {"ids": [1]} 单条 / {"ids": [1,2,3]} 批量
     *
     * @param request 包含ids数组
     * @return 成功信息（含成功删除数量）
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @DeleteMapping("/batch")
    public Result<String> batchDeleteFiles(@RequestBody BatchDeleteRequest request) {
        List<Integer> ids = request.getIds();
        if (ids == null || ids.isEmpty()) {
            return Result.error("文件ID列表不能为空");
        }
        try {
            // 先查出所有文件信息（不存在的id会抛异常）
            List<TrainingFile> files = trainingFileService.getFilesByIds(ids);

            // 逐个删除物理文件
            for (TrainingFile file : files) {
                try {
                    Files.deleteIfExists(Paths.get(file.getFilePath()));
                } catch (IOException e) {
                    // 物理文件删除失败不阻断整体流程，记录日志即可
                    e.printStackTrace();
                }
            }

            // 批量删除数据库记录
            trainingFileService.batchDeleteFiles(ids);

            return Result.success("成功删除 " + ids.size() + " 个文件");

        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("批量删除失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件扩展名
     *
     * @param filename 文件名
     * @return 扩展名(不含点)，如果没有扩展名返回空字符串
     */
    private String getFileExtension(String filename) {
        if (filename == null || filename.isEmpty()) {
            return "other";
        }
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == filename.length() - 1) {
            return "other";
        }
        String ext = filename.substring(lastDotIndex + 1).toLowerCase();
        switch (ext) {
            case "pdf": return "pdf";
            case "doc": case "docx": return "word";
            case "xls": case "xlsx": return "excel";
            case "ppt": case "pptx": return "ppt";
            case "jpg": case "jpeg": case "png": case "gif": case "bmp": case "svg": return "image";
            case "txt": case "md": case "csv": return "text";
            case "zip": case "rar": case "7z": case "tar": case "gz": return "archive";
            case "mp4": case "avi": case "mov": case "wmv": return "video";
            default: return "other";
        }
    }

    // ==================== 统计和筛选 ====================

    // /hot-files 和 /latest-files 端点已移除。
    // 请使用 GET /api/file/page?sortBy=downloadCount 替代 hot-files,
    // 使用 GET /api/file/page（默认按 create_time DESC）替代 latest-files。

    /**
     * 按分类获取文件数量统计
     * GET /api/file/category-stats
     * 权限: ALL
     *
     * @return 分类统计数据
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'EMPLOYEE')")
    @GetMapping("/category-stats")
    public Result<List<Map<String, Object>>> getCategoryStats() {
        List<Map<String, Object>> stats = trainingFileService.getCategoryStats();
        return Result.success(stats);
    }
}
