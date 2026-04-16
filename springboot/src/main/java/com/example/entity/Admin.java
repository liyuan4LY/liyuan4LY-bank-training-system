package com.example.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import java.io.Serializable;

/**
 * 管理员实体类
 * Administrator Entity
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class Admin extends Account implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String phone;
    private String email;
    private String avatar;
    private Integer isSuper;
    private String status;
}
