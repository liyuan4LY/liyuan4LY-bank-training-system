package com.example.entity;

import lombok.Data;
import java.io.Serializable;
import java.util.Date;

@Data
public class Notification implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String title;
    private String content;
    private String type;
    private Integer senderId;
    private String senderName;
    private String targetType;
    private Integer targetId;
    private String targetRole;
    private Integer isRead;
    private String priority;
    private Date createTime;
    private Date updateTime;
}