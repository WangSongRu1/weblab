package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduadmin.entity.Student;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface StudentMapper extends BaseMapper<Student> {

    /**
     * 选课事务的第一把锁：锁学生，保证同一个学生的并发选课串行校验学分/时间。
     */
    @Select("SELECT * FROM student WHERE id = #{id} FOR UPDATE")
    Student selectByIdForUpdate(@Param("id") Long id);

    /**
     * 课程选课学生涉及的行政班（用于在 schedule.class_id 为空时推导班级冲突）。
     */
    @Select("""
            SELECT DISTINCT s.class_id
            FROM enrollment e
            JOIN student s ON s.id = e.student_id
            WHERE e.course_id = #{courseId} AND s.class_id IS NOT NULL
            """)
    List<Long> selectClassIdsByCourseId(@Param("courseId") Long courseId);
}
