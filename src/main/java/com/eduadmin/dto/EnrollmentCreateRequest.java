package com.eduadmin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class EnrollmentCreateRequest {

    /**
     * 学生端可省略，后端会强制使用 Token 中的 refId；管理员代选时必须传。
     */
    private Long studentId;

    @NotNull(message = "课程不能为空")
    private Long courseId;
}
