package com.example.entity;

import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/**
 * 培训文件类别实体类
 * 对应数据库表：training_category
 */
@Data
public class TrainingCategory implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String name;          // 类别名称（唯一）
    private String description;   // 类别描述
    private Integer sortOrder;    // 排序权重（越小越靠前）
    private Date createTime;      // 创建时间
    private Date updateTime;      // 更新时间
}
