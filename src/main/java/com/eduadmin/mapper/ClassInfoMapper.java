package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.entity.ClassInfo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ClassInfoMapper extends BaseMapper<ClassInfo> {

    /** 分页 + 关键字模糊查询（班级名/专业/年级/班主任姓名），联表带出 headTeacherName */
    @Select("""
            <script>
            SELECT c.*, t.name AS headTeacherName
            FROM class_info c
            LEFT JOIN teacher t ON c.head_teacher_id = t.id
            <where>
              <if test="keyword != null and keyword != ''">
                (c.class_name LIKE CONCAT('%', #{keyword}, '%')
                 OR c.major LIKE CONCAT('%', #{keyword}, '%')
                 OR c.grade LIKE CONCAT('%', #{keyword}, '%')
                 OR t.name LIKE CONCAT('%', #{keyword}, '%'))
              </if>
            </where>
            ORDER BY c.id
            </script>
            """)
    IPage<ClassInfo> selectPageVO(Page<ClassInfo> page, @Param("keyword") String keyword);

    /** 单条详情（带班主任姓名） */
    @Select("""
            SELECT c.*, t.name AS headTeacherName
            FROM class_info c
            LEFT JOIN teacher t ON c.head_teacher_id = t.id
            WHERE c.id = #{id}
            """)
    ClassInfo selectDetail(@Param("id") Long id);

    /** 删除保护：该班级下是否仍有学生 */
    @Select("SELECT COUNT(*) FROM student WHERE class_id = #{classId}")
    long countStudents(@Param("classId") Long classId);
}
