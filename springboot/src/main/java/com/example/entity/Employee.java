package com.example.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.io.Serializable;

/**
 * 员工实体类
 * 对应数据库表：employee
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Employee extends Account implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String phone;
    private String email;
    private String sex;
    private String birth;
    private String avatar;
    private String department;  // 部门
    private String position;    // 职位
    private String hireDate;    // 入职日期
    private String status;      // 状态：ACTIVE/INACTIVE
}
