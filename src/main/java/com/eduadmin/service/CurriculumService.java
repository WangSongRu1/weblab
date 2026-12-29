package com.eduadmin.service;

import com.eduadmin.common.CurrentUser;

import java.util.List;
import java.util.Map;

/** 培养方案与按方案选课服务 [B2 / I] */
public interface CurriculumService {

    /** 学生各培养方案模块的学分进度、缺口与待选课程建议 */
    Map<String, Object> progress(Long requestedStudentId, CurrentUser user);

    /** 指定分类下按培养方案推荐的待选课程 */
    List<Map<String, Object>> suggestions(String category, Long requestedStudentId, CurrentUser user);
}
