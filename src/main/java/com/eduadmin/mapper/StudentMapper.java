package com.eduadmin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eduadmin.entity.Student;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface StudentMapper extends BaseMapper<Student> {

    /** 分页 + 关键字模糊查询（学号/姓名/性别/专业/年级/电话/班级名），联表带出 className */
    @Select("""
            <script>
            SELECT s.*, c.class_name AS className
            FROM student s
            LEFT JOIN class_info c ON s.class_id = c.id
            <where>
              <if test="keyword != null and keyword != ''">
                (s.student_no LIKE CONCAT('%', #{keyword}, '%')
                 OR s.name LIKE CONCAT('%', #{keyword}, '%')
                 OR s.gender LIKE CONCAT('%', #{keyword}, '%')
                 OR s.major LIKE CONCAT('%', #{keyword}, '%')
                 OR s.grade LIKE CONCAT('%', #{keyword}, '%')
                 OR s.phone LIKE CONCAT('%', #{keyword}, '%')
                 OR c.class_name LIKE CONCAT('%', #{keyword}, '%'))
              </if>
            </where>
            ORDER BY s.id
            </script>
            """)
    IPage<Student> selectPageVO(Page<Student> page, @Param("keyword") String keyword);

    /** 单条详情（带班级名称） */
    @Select("""
            SELECT s.*, c.class_name AS className
            FROM student s
            LEFT JOIN class_info c ON s.class_id = c.id
            WHERE s.id = #{id}
            """)
    Student selectDetail(@Param("id") Long id);

    /** 删除保护：该学生是否存在选课记录 */
    @Select("SELECT COUNT(*) FROM enrollment WHERE student_id = #{studentId}")
    long countEnrollments(@Param("studentId") Long studentId);
}
