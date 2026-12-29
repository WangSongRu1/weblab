package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduadmin.dto.EnrollmentView;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.entity.Student;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface EnrollmentMapper extends BaseMapper<Enrollment> {

    /**
     * 选课事务的第一把锁：锁学生，保证同一个学生的并发选课串行校验学分/时间。
     */
    @Select("SELECT * FROM student WHERE id = #{id} FOR UPDATE")
    Student selectStudentForUpdate(@Param("id") Long id);

    /**
     * 第二把锁：锁课程行，避免同一课程的并发选课超卖。
     */
    @Select("SELECT * FROM course WHERE id = #{id} FOR UPDATE")
    Course selectCourseForUpdate(@Param("id") Long id);

    /**
     * 课程选课学生涉及的行政班（B1 的 schedule 表没有 class_id，班级冲突由此推导）。
     */
    @Select("""
            SELECT DISTINCT s.class_id
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            WHERE e.course_id = #{courseId} AND e.status = 'NORMAL'
              AND e.semester = (SELECT semester FROM course WHERE id = #{courseId})
              AND s.class_id IS NOT NULL
            """)
    List<Long> selectClassIdsByCourseId(@Param("courseId") Long courseId);

    @Select("""
            <script>
            SELECT e.id, e.student_id, e.course_id, e.semester, e.score,
                   e.enroll_time, e.status,
                   s.name AS student_name, s.student_no,
                   c.name AS course_name, c.course_code, c.category, c.credits,
                   t.name AS teacher_name
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            JOIN course c ON c.id = e.course_id
            LEFT JOIN teacher t ON t.id = c.teacher_id
            <where>
                <if test="studentId != null">AND e.student_id = #{studentId}</if>
                <if test="courseId != null">AND e.course_id = #{courseId}</if>
                <if test="status != null and status != ''">AND e.status = #{status}</if>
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
                                     @Param("status") String status,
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
                <if test="status != null and status != ''">AND e.status = #{status}</if>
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
                    @Param("keyword") String keyword,
                    @Param("status") String status);

    @Select("""
            SELECT e.id, e.student_id, e.course_id, e.semester, e.score,
                   e.enroll_time, e.status,
                   s.name AS student_name, s.student_no,
                   c.name AS course_name, c.course_code, c.category, c.credits,
                   t.name AS teacher_name
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            JOIN course c ON c.id = e.course_id
            LEFT JOIN teacher t ON t.id = c.teacher_id
            WHERE e.id = #{id}
            """)
    EnrollmentView selectViewById(@Param("id") Long id);
}
