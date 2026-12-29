package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
    @DecimalMin(value = "0.5", message = "学分不能小于 0.5")
    private BigDecimal credits;

    @Min(value = 0, message = "学时不能为负数")
    private Integer hours;

    @Min(value = 1, message = "课程容量至少为 1")
    private Integer capacity;

    @Pattern(regexp = "\\d{4}-\\d{4}-[12]", message = "学期格式应为 2026-2027-1 或 2026-2027-2")
    private String semester;

    /** OPEN 开设中 / CLOSED 已停开 */
    private String status;

    /** 课程分类（培养方案模块）：通识必修 / 学科基础 / 专业核心 / 专业选修 / 实践环节 */
    @Pattern(regexp = "通识必修|学科基础|专业核心|专业选修|实践环节", message = "课程分类无效")
    private String category;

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
