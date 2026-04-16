package com.example.entity;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

@Data
public class EmployeeCourse implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer employeeId;
    private Integer courseId;
    private String name;
    private String no;
    private Date enrollTime;
    private String status;
    private BigDecimal score;
    private String employeeName;
    private String username;
    private String courseNo;
    private String startDate;
    private String endDate;
    private String courseStatus;
    private String teacher;
    private String location;
    private Integer times;
    private Date createTime;
    private Date updateTime;
}