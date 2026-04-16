package com.example.entity;

import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/**
 * 培训文件实体类
 * 对应数据库表：training_file
 */
@Data
public class TrainingFile implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String title;           // 文件标题
    private String fileName;        // 文件名称
    private String filePath;        // 文件路径
    private String fileType;        // 文件类型：PDF/WORD/EXCEL/PPT
    private Long fileSize;          // 文件大小（字节）
    private Integer categoryId;     // 文件分类ID（关联training_category表）
    private String category;        // 文件分类名称（关联查询）
    private String description;     // 文件描述
    private Integer uploaderId;     // 上传者ID
    private String uploaderName;    // 上传者姓名（关联查询）
    private Integer downloadCount;  // 下载次数
    private Date createTime;        // 上传时间
    private Date updateTime;        // 更新时间
}
