package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录账号实体（对应表 user）
 */
@Data
@TableName("`user`")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** BCrypt 哈希，禁止序列化返回给前端 */
    @JsonIgnore
    private String passwordHash;

    /** ADMIN / TEACHER / STUDENT */
    private String role;

    private String realName;

    /** ACTIVE / DISABLED */
    private String status;

    private LocalDateTime createdAt;
}
