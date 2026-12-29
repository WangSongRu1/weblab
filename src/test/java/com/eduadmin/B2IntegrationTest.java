package com.eduadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.eduadmin.service.AcademicReadService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 从 HTTP 层验证 B2 的真实行为（MockMvc + H2 + Spring 事务），覆盖前端实际调用参数。
 */
@SpringBootTest(properties = {
        "eduadmin.enrollment.max-credits=12",
        "spring.datasource.url=jdbc:h2:mem:eduadmin_b2;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = {"/schema-h2.sql", "/data-b2.sql"}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
class B2IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AcademicReadService academicReadService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String login(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("username", username, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return json(result).path("data").path("token").asText();
    }

    private JsonNode json(ResultActions actions) throws Exception {
        return json(actions.andReturn());
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private ResultActions postJson(String path, String token, String body) throws Exception {
        return mockMvc.perform(post(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions putJson(String path, String token, String body) throws Exception {
        return mockMvc.perform(put(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private JsonNode findCourseInB1List(String adminToken, long courseId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/courses")
                        .param("page", "1").param("size", "100")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        for (JsonNode course : json(result).path("data").path("list")) {
            if (course.path("id").asLong() == courseId) {
                return course;
            }
        }
        throw new AssertionError("B1 课程列表中找不到课程 " + courseId);
    }

    @Test
    void loginReturnsTokenAndProtectedEndpointsRequireAuthentication() throws Exception {
        String admin = login("admin", "admin123");
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.id").value(1));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(get("/api/stats/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void enrollmentRejectsDuplicateFullTimeConflictCreditAndOtherStudents() throws Exception {
        String student01 = login("student01", "123456");
        String student04 = login("student04", "123456");

        // 已选课程 1：重复选课
        JsonNode duplicate = json(postJson("/api/enrollments", student01, "{\"courseId\":1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409)));
        assertThat(duplicate.path("message").asText()).contains("已选过该课程");

        // 课程 4 容量 2，已被学生 1、3 选满
        JsonNode full = json(postJson("/api/enrollments", student04, "{\"courseId\":4}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409)));
        assertThat(full.path("message").asText()).contains("容量已满");

        // 课程 3 与已选的课程 1 同为周一 1-2 节
        JsonNode timeConflict = json(postJson("/api/enrollments", student01, "{\"courseId\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409)));
        assertThat(timeConflict.path("message").asText()).contains("数据结构").contains("时间冲突");

        // 学生 1 已有 11.5 学分，加大学英语 2 学分 > 测试上限 12
        JsonNode credit = json(postJson("/api/enrollments", student01, "{\"courseId\":5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409)));
        assertThat(credit.path("message").asText()).contains("学分上限");

        // 学生只能为本人选课
        mockMvc.perform(post("/api/enrollments").header(HttpHeaders.AUTHORIZATION, "Bearer " + student01)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":4,\"courseId\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void studentCanEnrollThenDropAndCapacityIsAvailableAgain() throws Exception {
        String student04 = login("student04", "123456");
        String student01 = login("student01", "123456");
        String teacher01 = login("teacher01", "123456");
        String teacher02 = login("teacher02", "123456");
        String admin = login("admin", "admin123");

        JsonNode created = json(postJson("/api/enrollments", student04, "{\"courseId\":5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("选课成功")));
        long enrollmentId = created.path("data").path("id").asLong();
        assertThat(enrollmentId).isPositive();
        assertThat(created.path("data").path("courseName").asText()).isEqualTo("大学英语");
        assertThat(created.path("data").path("score").isNull()).isTrue();

        // 跨模块联调：B1 的课程列表实时统计 B2 的选课，且 B1 删除保护能识别 B2 的选课记录
        JsonNode courseAfterEnroll = findCourseInB1List(admin, 5L);
        // 课程 5 在基线测试数据里已有学生 3 的 1 条选课，本次新增后变为 2/30。
        assertThat(courseAfterEnroll.path("enrolled").asLong()).isEqualTo(2L);
        assertThat(courseAfterEnroll.path("remaining").asLong()).isEqualTo(28L);
        JsonNode blockedDelete = json(mockMvc.perform(delete("/api/courses/5")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk()));
        assertThat(blockedDelete.path("code").asInt()).isEqualTo(409);
        assertThat(blockedDelete.path("message").asText()).contains("选课记录");

        mockMvc.perform(get("/api/enrollments").param("studentId", "4")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].teacherName").value("李秀兰"));

        // 学生查列表只能看到自己的记录，即使指定了 courseId
        mockMvc.perform(get("/api/enrollments").param("courseId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student01))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        // 教师只能看自己承担课程的学生名单
        mockMvc.perform(get("/api/enrollments").param("courseId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacher02))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        mockMvc.perform(get("/api/enrollments").param("courseId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + teacher01))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));

        // 学生不能退选别人的记录
        mockMvc.perform(delete("/api/enrollments/4")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student01))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));

        // 未出分可以退选，退选后名额恢复，可再次选上
        mockMvc.perform(delete("/api/enrollments/" + enrollmentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("退选成功"));
        mockMvc.perform(get("/api/enrollments").param("studentId", "4")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].status").value("WITHDRAWN"));
        mockMvc.perform(get("/api/enrollments").param("studentId", "4").param("status", "NORMAL")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/enrollments").param("studentId", "4").param("status", "WITHDRAWN")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].status").value("WITHDRAWN"));
        assertThat(findCourseInB1List(admin, 5L).path("enrolled").asLong()).isEqualTo(1L);
        mockMvc.perform(post("/api/enrollments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(enrollmentId))
                .andExpect(jsonPath("$.data.status").value("NORMAL"));
    }

    @Test
    void scoreRequiresTeacherOwnershipValidRangeAndLocksDropAfterScoring() throws Exception {
        String student01 = login("student01", "123456");
        String teacher01 = login("teacher01", "123456");
        String teacher02 = login("teacher02", "123456");
        String admin = login("admin", "admin123");

        // enrollment 1 是学生1的数据结构，任课教师是 teacher01
        mockMvc.perform(put("/api/enrollments/1/score").header(HttpHeaders.AUTHORIZATION, "Bearer " + teacher02)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":95}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        mockMvc.perform(put("/api/enrollments/1/score").header(HttpHeaders.AUTHORIZATION, "Bearer " + student01)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":95}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
        mockMvc.perform(put("/api/enrollments/1/score").header(HttpHeaders.AUTHORIZATION, "Bearer " + teacher01)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":101}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("成绩必须是 0-100 的数字"));

        putJson("/api/enrollments/1/score", teacher01, "{\"score\":95}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").value(95.0))
                .andExpect(jsonPath("$.message").value("成绩已保存"));

        mockMvc.perform(delete("/api/enrollments/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + student01))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.message").value("该课程已录入成绩，不能退选"));

        // 管理员可以清空成绩（前端把输入框清空时传 null）
        putJson("/api/enrollments/1/score", admin, "{\"score\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").isEmpty())
                .andExpect(jsonPath("$.message").value("成绩已清空"));
        mockMvc.perform(delete("/api/enrollments/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + student01))
                .andExpect(status().isOk());
    }

    @Test
    void warningsAndDashboardStatisticsUseTheSameRulesAsFrontendMock() throws Exception {
        String admin = login("admin", "admin123");

        // I 创新岗只读入口：直接复用同一套 GPA 口径，不重新算一遍
        assertThat(academicReadService.gpaOf(1L)).isEqualByComparingTo("3.80");
        assertThat(academicReadService.enrollmentsOf(1L)).hasSize(3);
        assertThat(academicReadService.warnings()).hasSize(2);

        mockMvc.perform(get("/api/students/warnings").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                // 学生2：两门不及格 => 高风险；即使 GPA<2 也不重复成两条
                .andExpect(jsonPath("$.data[0].studentId").value(2))
                .andExpect(jsonPath("$.data[0].level").value("HIGH"))
                .andExpect(jsonPath("$.data[0].failCount").value(2))
                .andExpect(jsonPath("$.data[0].failCourses[0]").value("数据结构"))
                .andExpect(jsonPath("$.data[0].gpa").value(0.0))
                .andExpect(jsonPath("$.data[0].warn").value(true))
                // 学生3：一门不及格 + GPA 0.58 => 中风险
                .andExpect(jsonPath("$.data[1].studentId").value(3))
                .andExpect(jsonPath("$.data[1].level").value("MEDIUM"))
                .andExpect(jsonPath("$.data[1].failCount").value(1))
                .andExpect(jsonPath("$.data[1].gpa").value(0.58))
                .andExpect(jsonPath("$.data[1].reason").value("GPA 0.58 低于 2.0"));

        mockMvc.perform(get("/api/stats/overview").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentCount").value(4))
                .andExpect(jsonPath("$.data.teacherCount").value(2))
                .andExpect(jsonPath("$.data.courseCount").value(7))
                .andExpect(jsonPath("$.data.classCount").value(2))
                .andExpect(jsonPath("$.data.enrollmentCount").value(8))
                .andExpect(jsonPath("$.data.warningCount").value(2))
                .andExpect(jsonPath("$.data.avgGpa").value(1.46))
                .andExpect(jsonPath("$.data.openCourseCount").value(6));

        mockMvc.perform(get("/api/stats/score-distribution").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].label").value("90-100"))
                .andExpect(jsonPath("$.data[0].count").value(1))
                .andExpect(jsonPath("$.data[1].count").value(2))
                .andExpect(jsonPath("$.data[2].count").value(0))
                .andExpect(jsonPath("$.data[3].count").value(2))
                .andExpect(jsonPath("$.data[4].count").value(3));

        mockMvc.perform(get("/api/stats/course-popularity").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("操作系统"))
                .andExpect(jsonPath("$.data[0].count").value(3));
    }

    @Test
    void scheduleListIsScopedAndManualScheduleReportsTeacherAndClassConflicts() throws Exception {
        String admin = login("admin", "admin123");
        String student01 = login("student01", "123456");
        String student04 = login("student04", "123456");
        String teacher01 = login("teacher01", "123456");

        // 学生不传查询条件 => 自动按本人课表；课程1两条 + 课程2一条 + 课程4一条
        mockMvc.perform(get("/api/schedule").header(HttpHeaders.AUTHORIZATION, "Bearer " + student01))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4));
        mockMvc.perform(get("/api/schedule").param("studentId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student04))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        // 选课页会用 courseId 查某门课时间，允许已登录用户读取
        mockMvc.perform(get("/api/schedule").param("courseId", "3")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + student01))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].courseName").value("体育(一)"));

        // 教师不能手动排课
        String validBody = "{\"courseId\":7,\"weekday\":1,\"startSection\":3,\"endSection\":4,"
                + "\"weekRange\":\"1-16\",\"classroom\":\"新教室\"}";
        mockMvc.perform(post("/api/schedule").header(HttpHeaders.AUTHORIZATION, "Bearer " + teacher01)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        // 给“数据库系统”排到周二1-2：同教师(李秀兰)+同班级(1班/2班)均与“操作系统”冲突
        String conflictBody = "{\"courseId\":4,\"weekday\":2,\"startSection\":1,\"endSection\":2,"
                + "\"weekRange\":\"1-16\",\"classroom\":\"新教室\"}";
        JsonNode conflict = json(postJson("/api/schedule", admin, conflictBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409)));
        List<String> types = new ArrayList<>();
        conflict.path("data").forEach(item -> types.add(item.path("type").asText()));
        assertThat(types).contains("TEACHER", "CLASS").doesNotContain("CLASSROOM");
        assertThat(conflict.path("message").asText()).isEqualTo("排课存在冲突");

        // 结束节次小于开始节次
        mockMvc.perform(post("/api/schedule").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseId\":7,\"weekday\":2,\"startSection\":4,\"endSection\":3,"
                                + "\"weekRange\":\"1-16\",\"classroom\":\"新教室\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("结束节次不能小于开始节次"));

        // 无冲突的新课程排课成功，并可删除（前端点击课表块删除）
        JsonNode created = json(postJson("/api/schedule", admin, validBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("排课成功")));
        long scheduleId = created.path("data").path("id").asLong();
        mockMvc.perform(get("/api/schedule").param("courseId", "7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].teacherName").value("李秀兰"));
        mockMvc.perform(delete("/api/schedule/" + scheduleId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("已删除"));
        mockMvc.perform(get("/api/schedule").param("courseId", "7")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void autoSchedulePlacesUnscheduledCoursesWithoutNewConflictsAndIsIdempotent() throws Exception {
        String admin = login("admin", "admin123");
        String student01 = login("student01", "123456");

        mockMvc.perform(post("/api/schedule/auto").header(HttpHeaders.AUTHORIZATION, "Bearer " + student01)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mockMvc.perform(post("/api/schedule/auto").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assigned.length()").value(2))
                .andExpect(jsonPath("$.data.assigned[0].courseId").value(6))
                .andExpect(jsonPath("$.data.assigned[1].courseId").value(7))
                .andExpect(jsonPath("$.data.failed.length()").value(0))
                .andExpect(jsonPath("$.message").value("自动排课完成：成功 2 条，失败 0 门"));

        mockMvc.perform(get("/api/schedule").param("courseId", "6")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                // 课程容量 30，最小可用教室为容量 40 的“实验楼 B-201”
                .andExpect(jsonPath("$.data[0].classroom").value("实验楼 B-201"));

        // 再点一次：已没有未排课程，不应重复插课
        mockMvc.perform(post("/api/schedule/auto").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assigned.length()").value(0))
                .andExpect(jsonPath("$.data.failed.length()").value(0))
                .andExpect(jsonPath("$.message").value("所有课程均已有课表"));

        // 答辩演示入口：清空当前学期后排，应重新产生课表而不是空结果
        mockMvc.perform(post("/api/schedule/auto").param("clear", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assigned.length()").value(org.hamcrest.Matchers.greaterThan(0)));
        mockMvc.perform(get("/api/schedule").param("courseId", "1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void autoScheduleReportsReadableFailureWhenNoRoomIsLargeEnough() throws Exception {
        String admin = login("admin", "admin123");
        // 新增一门没有课表、容量 1000 的课；默认教室池最大只有 120 人。
        jdbcTemplate.update("""
                INSERT INTO course
                    (id, course_code, name, teacher_id, credits, hours, capacity, semester, status)
                VALUES (8, 'BIG101', '千人通识课', 2, 2.0, 32, 1000, '2026-2027-1', 'OPEN')
                """);

        mockMvc.perform(post("/api/schedule/auto").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assigned.length()").value(2))
                .andExpect(jsonPath("$.data.failed.length()").value(1))
                .andExpect(jsonPath("$.data.failed[0].courseId").value(8))
                .andExpect(jsonPath("$.data.failed[0].reason").value(
                        org.hamcrest.Matchers.containsString("没有容量不少于 1000 人的教室")))
                .andExpect(jsonPath("$.message").value("自动排课完成：成功 2 条，失败 1 门"));

        mockMvc.perform(get("/api/schedule").param("courseId", "8")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
