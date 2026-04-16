package com.example.entity;

import lombok.Data;
import java.io.Serializable;
import java.util.Date;

/**
 * 缺勤记录实体类
 * 对应数据库表：absence_record
 */
@Data
public class AbsenceRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer employeeId;     // 员工ID
    private String employeeName;    // 员工姓名
    private String absenceDate;     // 缺勤日期
    private String absenceType;     // 缺勤类型：迟到/早退/旷工/请假
    private String reason;          // 缺勤原因
    private String remark;          // 备注
    private Date createTime;        // 记录时间
    private Date updateTime;        // 更新时间
    private String username;        // 员工工号（非数据库字段，JOIN查询填充/搜索参数）
}
