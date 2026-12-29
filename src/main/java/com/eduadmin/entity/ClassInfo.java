package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 班级实体（对应表 class_info）
 */
@Data
@TableName("class_info")
public class ClassInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "班级名称不能为空")
    private String className;

    private String major;

    private String grade;

    @NotNull(message = "班主任不能为空")
    private Long headTeacherId;

    /** 列表展示字段：班主任姓名（来自 teacher 联表） */
    @TableField(exist = false)
    private String headTeacherName;
}
