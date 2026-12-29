package com.eduadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.eduadmin.entity.User;
import com.eduadmin.mapper.UserMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B1 接口自测：认证 + 五表 CRUD（分页/模糊搜索/唯一性/删除保护/角色权限）
 * 使用 H2 内存库（MODE=MySQL），不依赖本机 MySQL。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthAndCrudIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private UserMapper userMapper;

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        return mapper.readTree(response.getBody());
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> res = rest.postForEntity("/api/auth/login",
                Map.of("username", username, "password", password), String.class);
        JsonNode body = json(res);
        assertThat(body.path("code").asInt()).isEqualTo(200);
        return body.path("data").path("token").asText();
    }

    private HttpHeaders headers(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            h.setBearerAuth(token);
        }
        return h;
    }

    private JsonNode get(String url, String token, Object... uriVariables) throws Exception {
        ResponseEntity<String> res = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(token)),
                String.class, uriVariables);
        return json(res);
    }

    private JsonNode send(HttpMethod method, String url, String token, Object body) throws Exception {
        ResponseEntity<String> res = rest.exchange(url, method, new HttpEntity<>(body, headers(token)), String.class);
        return json(res);
    }

    @Test
    void loginAndMe() throws Exception {
        String admin = login("admin", "admin123");
        assertThat(admin).isNotBlank();
        JsonNode me = get("/api/auth/me", admin);
        assertThat(me.path("code").asInt()).isEqualTo(200);
        assertThat(me.path("data").path("username").asText()).isEqualTo("admin");
        assertThat(me.path("data").path("role").asText()).isEqualTo("ADMIN");

        String student = login("student01", "123456");
        JsonNode studentMe = get("/api/auth/me", student);
        assertThat(studentMe.path("data").path("role").asText()).isEqualTo("STUDENT");
        assertThat(studentMe.path("data").path("refId").asLong()).isEqualTo(1L);
    }

    @Test
    void loginWithWrongPasswordReturns400() throws Exception {
        ResponseEntity<String> res = rest.postForEntity("/api/auth/login",
                Map.of("username", "admin", "password", "wrong-password"), String.class);
        JsonNode body = json(res);
        assertThat(body.path("code").asInt()).isEqualTo(400);
        assertThat(body.path("message").asText()).contains("用户名或密码错误");
    }

    @Test
    void unauthorizedWithoutToken() throws Exception {
        JsonNode body = get("/api/students", null);
        assertThat(body.path("code").asInt()).isEqualTo(401);
    }

    @Test
    void studentCrudAndPaginationAndValidation() throws Exception {
        String admin = login("admin", "admin123");

        // 分页 + 联表 className
        JsonNode page = get("/api/students?page=1&size=1", admin);
        assertThat(page.path("code").asInt()).isEqualTo(200);
        assertThat(page.path("data").path("total").asLong()).isEqualTo(2L);
        assertThat(page.path("data").path("list").size()).isEqualTo(1);
        assertThat(page.path("data").path("list").get(0).path("className").asText()).isEqualTo("计算机 2024-1 班");

        // 关键字模糊查询（中文，由 RestTemplate 自动做 URL 编码）
        JsonNode searched = get("/api/students?keyword={kw}", admin, "李");
        assertThat(searched.path("data").path("total").asLong()).isEqualTo(1L);
        assertThat(searched.path("data").path("list").get(0).path("name").asText()).isEqualTo("李明轩");

        // 新增
        Map<String, Object> body = new HashMap<>();
        body.put("studentNo", "S2024900");
        body.put("name", "测试学生");
        body.put("gender", "男");
        body.put("classId", 1);
        body.put("major", "计算机科学与技术");
        body.put("grade", "2024");
        body.put("phone", "13900000000");
        JsonNode created = send(HttpMethod.POST, "/api/students", admin, body);
        assertThat(created.path("code").asInt()).isEqualTo(200);
        assertThat(created.path("message").asText()).isEqualTo("新增成功");
        assertThat(created.path("data").path("className").asText()).isEqualTo("计算机 2024-1 班");
        long newId = created.path("data").path("id").asLong();

        // 学号重复 -> 409
        JsonNode duplicated = send(HttpMethod.POST, "/api/students", admin, body);
        assertThat(duplicated.path("code").asInt()).isEqualTo(409);

        // 必填校验 -> 400
        Map<String, Object> invalid = new HashMap<>(body);
        invalid.put("studentNo", "S2024901");
        invalid.put("name", "");
        JsonNode invalidRes = send(HttpMethod.POST, "/api/students", admin, invalid);
        assertThat(invalidRes.path("code").asInt()).isEqualTo(400);

        // 修改
        Map<String, Object> update = new HashMap<>(body);
        update.put("name", "测试学生改");
        JsonNode updated = send(HttpMethod.PUT, "/api/students/" + newId, admin, update);
        assertThat(updated.path("code").asInt()).isEqualTo(200);
        assertThat(updated.path("data").path("name").asText()).isEqualTo("测试学生改");

        // 新增学生自动创建账号；禁用后旧 Token 立即失效
        String newStudentToken = login("S2024900", "123456");
        User account = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, "S2024900"));
        account.setStatus("DISABLED");
        userMapper.updateById(account);
        JsonNode disabledMe = get("/api/auth/me", newStudentToken);
        assertThat(disabledMe.path("code").asInt()).isEqualTo(401);
        account.setStatus("ACTIVE");
        userMapper.updateById(account);

        // 删除（无选课记录）-> 成功，账号同步删除
        JsonNode deleted = send(HttpMethod.DELETE, "/api/students/" + newId, admin, null);
        assertThat(userMapper.selectById(account.getId())).isNull();
        assertThat(deleted.path("code").asInt()).isEqualTo(200);
        assertThat(deleted.path("message").asText()).isEqualTo("删除成功");

        // 删除有选课记录的学生 1 -> 409 拒绝
        JsonNode blocked = send(HttpMethod.DELETE, "/api/students/1", admin, null);
        assertThat(blocked.path("code").asInt()).isEqualTo(409);
    }

    @Test
    void roleGuardAndCourseClassTeacherViews() throws Exception {
        String student = login("student01", "123456");

        // 学生可读课程列表（含教师名、已选/剩余名额）
        JsonNode courses = get("/api/courses?page=1&size=10", student);
        assertThat(courses.path("code").asInt()).isEqualTo(200);
        JsonNode first = courses.path("data").path("list").get(0);
        assertThat(first.path("teacherName").asText()).isEqualTo("王建国");
        assertThat(first.path("enrolled").asLong()).isEqualTo(1L);
        assertThat(first.path("remaining").asLong()).isEqualTo(59L);

        // 学生不能新增课程 -> 403
        Map<String, Object> courseBody = new HashMap<>();
        courseBody.put("courseCode", "CS999");
        courseBody.put("name", "测试课程");
        courseBody.put("teacherId", 1);
        courseBody.put("credits", 2.0);
        courseBody.put("hours", 32);
        courseBody.put("capacity", 30);
        JsonNode denied = send(HttpMethod.POST, "/api/courses", student, courseBody);
        assertThat(denied.path("code").asInt()).isEqualTo(403);

        // 管理员可新增课程，返回带 teacherName 的视图
        String admin = login("admin", "admin123");
        JsonNode created = send(HttpMethod.POST, "/api/courses", admin, courseBody);
        assertThat(created.path("code").asInt()).isEqualTo(200);
        assertThat(created.path("data").path("teacherName").asText()).isEqualTo("王建国");
        assertThat(created.path("data").path("status").asText()).isEqualTo("OPEN");

        // 班级列表带班主任姓名；教师列表分页
        JsonNode classes = get("/api/classes?page=1&size=10", admin);
        assertThat(classes.path("data").path("list").get(0).path("headTeacherName").asText()).isEqualTo("王建国");
        JsonNode teachers = get("/api/teachers?page=1&size=10", admin);
        assertThat(teachers.path("data").path("total").asLong()).isEqualTo(1L);

        // 班级下有学生 -> 删除 409；教师承担课程 -> 删除 409
        JsonNode classDel = send(HttpMethod.DELETE, "/api/classes/1", admin, null);
        assertThat(classDel.path("code").asInt()).isEqualTo(409);
        JsonNode teacherDel = send(HttpMethod.DELETE, "/api/teachers/1", admin, null);
        assertThat(teacherDel.path("code").asInt()).isEqualTo(409);
    }
}
