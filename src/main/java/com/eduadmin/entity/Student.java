package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 学生档案实体（对应表 student）
 */
@Data
@TableName("student")
public class Student {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联登录账号 user.id（可为空） */
    private Long userId;

    @NotBlank(message = "学号不能为空")
    private String studentNo;

    @NotBlank(message = "姓名不能为空")
    private String name;

    private String gender;

    @NotNull(message = "所属班级不能为空")
    private Long classId;

    private String major;

    private String grade;

    private String phone;

    /** 列表展示字段：班级名称（来自 class_info 联表） */
    @TableField(exist = false)
    private String className;
}
