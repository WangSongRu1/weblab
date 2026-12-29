package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.entity.Course;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CourseMapper extends BaseMapper<Course> {

    /** 分页 + 关键字模糊查询（课程代码/课程名/任课教师/学期），联表统计已选与剩余名额 */
    @Select("""
            <script>
            SELECT c.*, t.name AS teacherName,
                   COALESCE(e.cnt, 0) AS enrolled,
                   GREATEST(c.capacity - COALESCE(e.cnt, 0), 0) AS remaining
            FROM course c
            LEFT JOIN teacher t ON c.teacher_id = t.id
            LEFT JOIN (SELECT course_id, semester, COUNT(*) AS cnt FROM enrollment WHERE status = 'NORMAL' GROUP BY course_id, semester) e ON e.course_id = c.id AND e.semester = c.semester
            <where>
              <if test="keyword != null and keyword != ''">
                (c.course_code LIKE CONCAT('%', #{keyword}, '%')
                 OR c.name LIKE CONCAT('%', #{keyword}, '%')
                 OR t.name LIKE CONCAT('%', #{keyword}, '%')
                 OR c.semester LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="category != null and category != ''">
                AND c.category = #{category}
              </if>
            </where>
            ORDER BY c.id
            </script>
            """)
    IPage<Course> selectPageVO(Page<Course> page,
                               @Param("keyword") String keyword,
                               @Param("category") String category);

    /** 单条详情（带教师姓名、已选人数、剩余名额） */
    @Select("""
            SELECT c.*, t.name AS teacherName,
                   COALESCE(e.cnt, 0) AS enrolled,
                   GREATEST(c.capacity - COALESCE(e.cnt, 0), 0) AS remaining
            FROM course c
            LEFT JOIN teacher t ON c.teacher_id = t.id
            LEFT JOIN (SELECT course_id, semester, COUNT(*) AS cnt FROM enrollment WHERE status = 'NORMAL' GROUP BY course_id, semester) e ON e.course_id = c.id AND e.semester = c.semester
            WHERE c.id = #{id}
            """)
    Course selectDetail(@Param("id") Long id);

    /** 删除保护：该课程是否存在选课记录 */
    @Select("SELECT COUNT(*) FROM enrollment WHERE course_id = #{courseId}")
    long countEnrollments(@Param("courseId") Long courseId);

    /** 删除保护：该课程是否存在排课记录 */
    @Select("SELECT COUNT(*) FROM schedule WHERE course_id = #{courseId}")
    long countSchedules(@Param("courseId") Long courseId);
}
