package com.example.entity;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 请假申请实体类
 * 对应数据库表：leave_request
 */
@Data
public class LeaveRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private Integer employeeId;
    private String employeeName;
    private String username;
    private String leaveType;
    private String startDate;
    private String endDate;
    private BigDecimal days;
    private String reason;
    private String status;
    private Integer approverId;
    private String approverName;
    private Date approveTime;
    private String approveComment;
    private Date createTime;
}