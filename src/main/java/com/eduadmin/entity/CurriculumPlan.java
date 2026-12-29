package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/** 培养方案模块要求（对应表 curriculum_plan） */
@Data
@TableName("curriculum_plan")
public class CurriculumPlan {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 课程分类/模块名：通识必修 / 学科基础 / 专业核心 / 专业选修 / 实践环节 */
    private String category;

    /** 要求修满学分 */
    private BigDecimal requiredCredits;

    /** 建议最少修读门数 */
    private Integer minCourses;

    /** 1 必修模块 / 0 选修模块 */
    private Integer isRequired;

    /** 模块说明 */
    private String description;

    /** 展示顺序 */
    private Integer sortOrder;
}
