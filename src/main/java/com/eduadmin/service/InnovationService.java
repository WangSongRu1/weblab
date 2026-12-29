package com.eduadmin.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.eduadmin.common.ApiException;
import com.eduadmin.common.CurrentUser;
import com.eduadmin.domain.GradeCalculator;
import com.eduadmin.entity.Course;
import com.eduadmin.entity.Enrollment;
import com.eduadmin.entity.RecommendationLog;
import com.eduadmin.entity.Student;
import com.eduadmin.mapper.CourseMapper;
import com.eduadmin.mapper.EnrollmentMapper;
import com.eduadmin.mapper.RecommendationLogMapper;
import com.eduadmin.mapper.StudentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 智慧教务创新模块：可解释推荐、学业画像、离线学业助手。 */
@Service
@RequiredArgsConstructor
public class InnovationService {
    private final StudentMapper studentMapper;
    private final CourseMapper courseMapper;
    private final EnrollmentMapper enrollmentMapper;
    private final RecommendationLogMapper recommendationLogMapper;
    private final OllamaClient ollamaClient;

    @Value("${eduadmin.current-semester:2026-2027-1}")
    private String currentSemester;

    @Transactional(readOnly = true)
    public Map<String, Object> profile(Long requestedStudentId, CurrentUser user) {
        Long studentId = resolveStudentId(requestedStudentId, user);
        List<Enrollment> mine = activeEnrollments(studentId);
        List<Course> courses = courseMapper.selectList(null);
        Map<Long, Course> courseById = new HashMap<>();
        courses.forEach(c -> courseById.put(c.getId(), c));
        BigDecimal gpa = GradeCalculator.gpa(mine, courseById);
        double doneCredits = mine.stream()
                .filter(GradeCalculator::isPassed)
                .map(e -> courseById.get(e.getCourseId()))
                .filter(c -> c != null && c.getCredits() != null)
                .mapToDouble(c -> c.getCredits().doubleValue()).sum();

        List<Map<String, Object>> trend = new ArrayList<>();
        String[] semesters = {"2024-2025-1", "2024-2025-2", "2025-2026-1", currentSemester};
        for (String semester : semesters) {
            List<Enrollment> term = enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                    .eq(Enrollment::getStudentId, studentId)
                    .eq(Enrollment::getStatus, "NORMAL")
                    .eq(Enrollment::getSemester, semester));
            BigDecimal termGpa = GradeCalculator.gpa(term, courseById);
            trend.add(Map.of("semester", semester, "gpa", termGpa == null ? 0 : termGpa.doubleValue()));
        }
        List<String> dimensions = List.of("专业基础", "编程能力", "数据分析", "工程实践", "外语通识");
        List<Integer> values = radarValues(mine, courseById);
        Map<String, Object> radar = new LinkedHashMap<>();
        radar.put("dimensions", dimensions);
        radar.put("values", values);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("studentId", studentId);
        result.put("gpa", gpa == null ? 0 : gpa.doubleValue());
        result.put("doneCredits", BigDecimal.valueOf(doneCredits).setScale(1, RoundingMode.HALF_UP).doubleValue());
        result.put("requiredCredits", 160);
        result.put("gpaTrend", trend);
        result.put("radar", radar);
        result.put("algorithm", "RULE_BASED_V1");
        return result;
    }

    @Transactional
    public List<Map<String, Object>> recommend(Long requestedStudentId, CurrentUser user) {
        Long studentId = resolveStudentId(requestedStudentId, user);
        return recommendList(studentId, true);
    }

    private List<Map<String, Object>> recommendList(Long studentId, boolean writeLog) {
        List<Long> enrolledIds = activeEnrollments(studentId).stream().map(Enrollment::getCourseId).toList();
        List<Map<String, Object>> recommendations = new ArrayList<>();
        for (Course course : courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .eq(Course::getSemester, currentSemester).eq(Course::getStatus, "OPEN"))) {
            if (enrolledIds.contains(course.getId())) continue;
            Course detail = courseMapper.selectDetail(course.getId());
            long remaining = detail == null || detail.getRemaining() == null ? 0 : detail.getRemaining();
            if (remaining <= 0) continue;
            int score = Math.min(98, 72 + (int) Math.min(12, remaining)
                    + (course.getCredits() != null && course.getCredits().doubleValue() <= 4 ? 5 : 0)
                    + Math.floorMod(course.getId(), 5));
            List<String> reasons = new ArrayList<>();
            reasons.add("当前学期开放选课，且剩余 " + remaining + " 个名额");
            reasons.add(course.getCredits() + " 学分，适合纳入本学期学习计划");
            if (remaining >= 20) reasons.add("课程余量充足，录取机会较高");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("courseId", course.getId());
            item.put("courseName", course.getName());
            item.put("courseCode", course.getCourseCode());
            item.put("credits", course.getCredits());
            item.put("matchScore", score);
            item.put("reasons", reasons);
            item.put("algorithm", "RULE_BASED_V1");
            recommendations.add(item);

            if (writeLog) {
                RecommendationLog log = new RecommendationLog();
                log.setStudentId(studentId);
                log.setCourseId(course.getId());
                log.setAlgorithm("RULE");
                log.setMatchScore(score);
                log.setReason(String.join("；", reasons));
                log.setCreatedAt(LocalDateTime.now().withNano(0));
                recommendationLogMapper.insert(log);
            }
        }
        recommendations.sort(Comparator.comparingInt((Map<String, Object> m) -> (Integer) m.get("matchScore")).reversed());
        return recommendations.stream().limit(6).toList();
    }

    /**
     * 学业助手：优先调用本地 Ollama 模型（qwen2.5:0.5b），把真实学业数据作为上下文拼进 prompt，
     * 模型不可用 / 超时则自动回退到离线规则引擎，保证离线也能演示。
     */
    public Map<String, Object> advice(String question, Long requestedStudentId, CurrentUser user) {
        Long studentId = resolveStudentId(requestedStudentId, user);
        if (question == null || question.trim().isEmpty()) throw new ApiException(400, "问题不能为空");
        String q = question.trim();
        Map<String, Object> profile = profile(studentId, user);
        List<Map<String, Object>> recommendations = recommendList(studentId, false);
        String ruleAnswer = ruleAnswer(q, studentId, profile, recommendations);
        String llmAnswer = askLocalModel(ruleAnswer);
        boolean degraded = llmAnswer == null;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("answer", degraded ? ruleAnswer : llmAnswer);
        result.put("degraded", degraded);
        result.put("engine", degraded ? "OFFLINE_RULE_ENGINE" : "OLLAMA:" + ollamaClient.modelName());
        result.put("studentId", studentId);
        return result;
    }

    /** 离线规则引擎：按关键词分支生成回答（模型不可用时兜底）。 */
    private String ruleAnswer(String q, Long studentId, Map<String, Object> profile,
                              List<Map<String, Object>> recommendations) {
        if (q.contains("重修") || q.contains("不及格")) {
            List<String> failed = failedCourseNames(studentId);
            return failed.isEmpty()
                    ? "当前有效选课记录中没有不及格课程。建议保持当前 GPA，并优先完成专业必修课程。"
                    : "检测到不及格课程：" + String.join("、", failed) + "。建议在下一学期关注重修通知，先修复必修学分，再安排拓展课程。";
        } else if (q.contains("选课") || q.contains("下学期") || q.contains("推荐")) {
            return recommendations.isEmpty() ? "当前没有更多开放课程，建议咨询教务老师后续选课安排。"
                    : "结合余量、学分和培养计划，建议优先了解：" + recommendations.stream().limit(3)
                            .map(r -> r.get("courseName") + "（匹配 " + r.get("matchScore") + "%）")
                            .toList().toString() + "。推荐理由可在推荐列表中查看。";
        }
        return "你当前 GPA 为 " + profile.get("gpa") + "，已获 " + profile.get("doneCredits")
                + " 学分。建议先保障必修课通过率，再结合兴趣选择 1—2 门拓展课程，并定期查看学业预警。";
    }

    /** 本地模型只做"润色"：把规则引擎已确定的结论改写得更亲切自然；失败或输出异常返回 null 由调用方降级。 */
    private String askLocalModel(String ruleAnswer) {
        if (ollamaClient == null || !ollamaClient.isEnabled()) {
            return null;
        }
        // 0.5B 小模型对长上下文容易"复读"，因此只给一句待改写的话，结论与数据由规则引擎保证
        String system = "你是学业助手。把用户给出的句子改写得更亲切、更通顺，不超过 90 字。"
                + "必须保留所有课程名、数字和结论，不得新增或删除信息，只输出改写后的一句话，不要标题或前缀。";
        String polished = ollamaClient.chat(system, "改写这句话：" + ruleAnswer);
        if (polished == null) {
            return null;
        }
        return sanitizeModelOutput(polished, ruleAnswer);
    }

    /** 校验小模型输出：剥掉偶发前缀，复读提示词、夹带【】标签或长度异常的视为无效。 */
    private String sanitizeModelOutput(String raw, String ruleAnswer) {
        String cleaned = raw.replaceFirst("^\\s*【[^】]{0,12}】\\s*", "").trim();
        if (cleaned.isEmpty() || cleaned.length() > 220 || cleaned.length() < 8) {
            return null;
        }
        if (cleaned.contains("改写这句话") || cleaned.contains("【") || cleaned.equals(ruleAnswer)) {
            return null;
        }
        return cleaned;
    }

    private List<String> failedCourseNames(Long studentId) {
        return activeEnrollments(studentId).stream()
                .filter(GradeCalculator::isFailed)
                .map(e -> courseMapper.selectById(e.getCourseId()))
                .filter(Objects::nonNull).map(Course::getName).toList();
    }

    private List<Enrollment> activeEnrollments(Long studentId) {
        return enrollmentMapper.selectList(Wrappers.<Enrollment>lambdaQuery()
                .eq(Enrollment::getStudentId, studentId)
                .eq(Enrollment::getStatus, "NORMAL")
                .eq(Enrollment::getSemester, currentSemester));
    }

    private Long resolveStudentId(Long requested, CurrentUser user) {
        if (user.isStudent()) {
            if (user.refId() == null) throw new ApiException(403, "当前账号未关联学生档案");
            if (requested != null && !Objects.equals(requested, user.refId())) throw new ApiException(403, "只能查看本人的学业数据");
            return user.refId();
        }
        if (!user.isAdmin() && !user.isTeacher()) throw new ApiException(403, "无权限");
        if (requested == null || studentMapper.selectById(requested) == null) throw new ApiException(404, "学生不存在");
        return requested;
    }

    private List<Integer> radarValues(List<Enrollment> mine, Map<Long, Course> courseById) {
        List<List<Double>> groups = new ArrayList<>();
        for (int i = 0; i < 5; i++) groups.add(new ArrayList<>());
        for (Enrollment e : mine) {
            Course c = courseById.get(e.getCourseId());
            if (c == null || e.getScore() == null) continue;
            int index = category(c.getName());
            groups.get(index).add(e.getScore().doubleValue());
        }
        List<Integer> values = new ArrayList<>();
        for (List<Double> group : groups) {
            values.add(group.isEmpty() ? 60 : (int) Math.round(group.stream().mapToDouble(Double::doubleValue).average().orElse(60)));
        }
        return values;
    }

    private int category(String name) {
        if (name == null) return 4;
        if (name.contains("数学") || name.contains("物理") || name.contains("离散")) return 0;
        if (name.contains("编程") || name.contains("Java") || name.contains("程序") || name.contains("数据结构")) return 1;
        if (name.contains("数据") || name.contains("统计") || name.contains("算法")) return 2;
        if (name.contains("工程") || name.contains("系统") || name.contains("数据库") || name.contains("软件")) return 3;
        return 4;
    }
}
