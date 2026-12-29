package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduadmin.dto.ScheduleView;
import com.eduadmin.entity.Schedule;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface ScheduleMapper extends BaseMapper<Schedule> {

    @Select("""
            <script>
            SELECT sv.id, sv.course_id, sv.weekday, sv.start_section, sv.end_section,
                   sv.week_range, sv.classroom,
                   c.name AS course_name, c.course_code, c.category, c.credits,
                   c.teacher_id, t.name AS teacher_name
            FROM schedule sv
            JOIN course c ON c.id = sv.course_id
            LEFT JOIN teacher t ON t.id = c.teacher_id
            <where>
                <if test="studentId != null">
                    AND EXISTS (
                        SELECT 1 FROM enrollment e
                        WHERE e.student_id = #{studentId} AND e.course_id = sv.course_id
                          AND e.status = 'NORMAL' AND e.semester = c.semester
                    )
                </if>
                <if test="teacherId != null">AND c.teacher_id = #{teacherId}</if>
                <if test="courseId != null">AND sv.course_id = #{courseId}</if>
            </where>
            ORDER BY sv.weekday ASC, sv.start_section ASC, sv.id ASC
            </script>
            """)
    List<ScheduleView> selectViews(@Param("studentId") Long studentId,
                                   @Param("teacherId") Long teacherId,
                                   @Param("courseId") Long courseId);

    /**
     * 冲突检测需要基于全量课表：某候选占用是否与任意已有课表重叠。
     */
    default List<ScheduleView> selectAllViews() {
        return selectViews(null, null, null);
    }

    @Select("""
            SELECT sv.id, sv.course_id, sv.weekday, sv.start_section, sv.end_section,
                   sv.week_range, sv.classroom,
                   c.name AS course_name, c.course_code, c.category, c.credits,
                   c.teacher_id, t.name AS teacher_name
            FROM schedule sv
            JOIN course c ON c.id = sv.course_id
            LEFT JOIN teacher t ON t.id = c.teacher_id
            WHERE sv.id = #{id}
            """)
    ScheduleView selectViewById(@Param("id") Long id);
}
