package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 推荐结果留痕，用于统计推荐命中率与解释算法输出。 */
@Data
@TableName("recommendation_log")
public class RecommendationLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long studentId;
    private Long courseId;
    @TableField("algorithm_type")
    private String algorithm;
    private Integer matchScore;
    private String reason;
    private LocalDateTime createdAt;
}
