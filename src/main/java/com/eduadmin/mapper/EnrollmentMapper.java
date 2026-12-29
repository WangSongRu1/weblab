package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduadmin.dto.EnrollmentView;
import com.eduadmin.entity.Enrollment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface EnrollmentMapper extends BaseMapper<Enrollment> {

    @Select("""
            <script>
            SELECT e.id, e.student_id, e.course_id, e.semester, e.score,
                   e.enroll_time, e.status,
                   s.name AS student_name, s.student_no,
                   c.name AS course_name, c.course_code, c.credits,
                   t.name AS teacher_name
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            JOIN course c ON c.id = e.course_id
            LEFT JOIN teacher t ON t.id = c.teacher_id
            <where>
                <if test="studentId != null">AND e.student_id = #{studentId}</if>
                <if test="courseId != null">AND e.course_id = #{courseId}</if>
                <if test="keyword != null and keyword != ''">
                    AND (
                        s.name LIKE CONCAT('%', #{keyword}, '%')
                        OR s.student_no LIKE CONCAT('%', #{keyword}, '%')
                        OR c.name LIKE CONCAT('%', #{keyword}, '%')
                        OR c.course_code LIKE CONCAT('%', #{keyword}, '%')
                    )
                </if>
            </where>
            ORDER BY e.id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<EnrollmentView> selectViews(@Param("studentId") Long studentId,
                                     @Param("courseId") Long courseId,
                                     @Param("keyword") String keyword,
                                     @Param("offset") int offset,
                                     @Param("size") int size);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            JOIN course c ON c.id = e.course_id
            <where>
                <if test="studentId != null">AND e.student_id = #{studentId}</if>
                <if test="courseId != null">AND e.course_id = #{courseId}</if>
                <if test="keyword != null and keyword != ''">
                    AND (
                        s.name LIKE CONCAT('%', #{keyword}, '%')
                        OR s.student_no LIKE CONCAT('%', #{keyword}, '%')
                        OR c.name LIKE CONCAT('%', #{keyword}, '%')
                        OR c.course_code LIKE CONCAT('%', #{keyword}, '%')
                    )
                </if>
            </where>
            </script>
            """)
    long countViews(@Param("studentId") Long studentId,
                    @Param("courseId") Long courseId,
                    @Param("keyword") String keyword);

    @Select("""
            SELECT e.id, e.student_id, e.course_id, e.semester, e.score,
                   e.enroll_time, e.status,
                   s.name AS student_name, s.student_no,
                   c.name AS course_name, c.course_code, c.credits,
                   t.name AS teacher_name
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            JOIN course c ON c.id = e.course_id
            LEFT JOIN teacher t ON t.id = c.teacher_id
            WHERE e.id = #{id}
            """)
    EnrollmentView selectViewById(@Param("id") Long id);
}
