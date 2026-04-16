package com.example.entity;

import lombok.Data;
import java.io.Serializable;

/**
 * 培训课程实体类
 * 对应数据库表：course
 */
@Data
public class Course implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String name;
    private String no;
    private String description;
    private String times;
    private String teacher;
    private String location;    // 培训地点
    private String startDate;   // 开始日期
    private String endDate;     // 结束日期
    private Integer capacity;   // 容量（最多人数）
    private Integer enrolled;   // 已报名人数
    private String status;      // 状态：ACTIVE/INACTIVE
}
