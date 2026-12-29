package com.eduadmin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 排课记录（B2）。weekday: 1=周一...7=周日；节次 1..12；weekRange 形如 1-16 或 1-8,10-16。
 * classId 是可选的行政班信息：为空时，班级冲突按该课程选课学生所在班级推导。
 */
@Data
@TableName("schedule")
public class Schedule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long courseId;
    private Integer weekday;
    private Integer startSection;
    private Integer endSection;
    private String weekRange;
    private String classroom;
    private Long classId;
}
