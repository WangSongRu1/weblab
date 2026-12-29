package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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

    @Pattern(regexp = "男|女", message = "性别只能是男或女")
    private String gender;

    @NotNull(message = "所属班级不能为空")
    private Long classId;

    private String major;

    private String grade;

    @Size(max = 20, message = "联系电话不能超过 20 个字符")
    @Pattern(regexp = "[0-9+\\-() ]{0,20}", message = "联系电话格式不正确")
    private String phone;

    /** 列表展示字段：班级名称（来自 class_info 联表） */
    @TableField(exist = false)
    private String className;
}
