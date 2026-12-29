package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 课程主表实体（对应表 course）
 */
@Data
@TableName("course")
public class Course {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "课程代码不能为空")
    private String courseCode;

    @NotBlank(message = "课程名称不能为空")
    private String name;

    @NotNull(message = "任课教师不能为空")
    private Long teacherId;

    @NotNull(message = "学分不能为空")
    private BigDecimal credits;

    private Integer hours;

    private Integer capacity;

    private String semester;

    /** OPEN 开设中 / CLOSED 已停开 */
    private String status;

    /** 列表展示字段：任课教师姓名（来自 teacher 联表） */
    @TableField(exist = false)
    private String teacherName;

    /** 列表展示字段：已选人数（来自 enrollment 统计） */
    @TableField(exist = false)
    private Long enrolled;

    /** 列表展示字段：剩余名额 = capacity - enrolled */
    @TableField(exist = false)
    private Long remaining;
}
