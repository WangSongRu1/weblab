package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduadmin.dto.CoursePopularity;
import com.eduadmin.entity.Course;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface CourseMapper extends BaseMapper<Course> {

    /**
     * 锁定课程行后再统计人数并插入选课，避免并发超卖。
     */
    @Select("SELECT * FROM course WHERE id = #{id} FOR UPDATE")
    Course selectByIdForUpdate(@Param("id") Long id);

    @Select("""
            SELECT c.name AS name, COUNT(e.id) AS `count`
            FROM course c
            LEFT JOIN enrollment e ON e.course_id = c.id
            GROUP BY c.id, c.name
            ORDER BY COUNT(e.id) DESC, c.id ASC
            LIMIT 10
            """)
    List<CoursePopularity> selectCoursePopularity();
}
