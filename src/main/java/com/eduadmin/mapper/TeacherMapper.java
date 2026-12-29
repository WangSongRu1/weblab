package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduadmin.entity.Teacher;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface TeacherMapper extends BaseMapper<Teacher> {

    /** 删除保护：该教师是否仍承担课程 */
    @Select("SELECT COUNT(*) FROM course WHERE teacher_id = #{teacherId}")
    long countCourses(@Param("teacherId") Long teacherId);

    /** 删除保护：该教师是否担任班主任 */
    @Select("SELECT COUNT(*) FROM class_info WHERE head_teacher_id = #{teacherId}")
    long countHeadClasses(@Param("teacherId") Long teacherId);
}
