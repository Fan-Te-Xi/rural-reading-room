package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import cn.shuxiang.room.bootstrap.SeedStore;

import com.fasterxml.jackson.databind.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** 接口集成测试共用的登录、CSRF 请求和造数工具。测试运行在独立的 test 配置中。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiSupport {
    @Autowired MockMvc mvc;
    @Autowired SeedStore db;
    @Autowired ObjectMapper json;

    /** 通过登录接口取得 MockMvc 会话，后续请求以该身份执行。 */
    MockHttpSession login(String name) throws Exception {
        var response =
                mvc.perform(
                                post("/api/auth/login")
                                        .with(csrf())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                db.encode(
                                                        Map.of(
                                                                "username",
                                                                name,
                                                                "password",
                                                                "qh110"))))
                        .andReturn();
        assertThat(response.getResponse().getStatus()).isEqualTo(200);
        return (MockHttpSession) response.getRequest().getSession(false);
    }

    /** 为请求添加会话和令牌，先断言状态码再读取 JSON，失败时保留后端提示。 */
    JsonNode call(
            MockHttpSession session, MockHttpServletRequestBuilder request, Object input, int code)
            throws Exception {
        if (session != null) request.session(session);
        if (input != null)
            request.contentType(MediaType.APPLICATION_JSON).content(db.encode(input));
        var result = mvc.perform(request.with(csrf())).andReturn().getResponse();
        var content = result.getContentAsString(StandardCharsets.UTF_8);
        assertThat(result.getStatus()).as(content).isEqualTo(code);
        JsonNode envelope = json.readTree(content);
        assertThat(envelope.path("code").asInt()).as(content).isEqualTo(code);
        assertThat(envelope.path("status").asText()).isEqualTo(code == 200 ? "success" : "error");
        assertThat(envelope.path("message").asText()).isNotBlank();
        assertThat(envelope.has("data")).isTrue();
        if (code != 200) assertThat(envelope.get("data").isNull()).isTrue();
        return envelope.get("data");
    }

    JsonNode getOk(MockHttpSession s, String path) throws Exception {
        return call(s, get("/api" + path), null, 200);
    }

    JsonNode postOk(MockHttpSession s, String path, Object body) throws Exception {
        return call(s, post("/api" + path), body, 200);
    }

    /** 新建测试借阅证，返回读者内部编号。 */
    long member(MockHttpSession s, String card) throws Exception {
        return postOk(s, "/members", Map.of("name", "测试读者", "cardNo", card, "active", true))
                .get("id")
                .asLong();
    }

    /** 入库两册相同书目，方便测试不同馆藏码能否独立流通。 */
    JsonNode newBook(MockHttpSession s) throws Exception {
        return postOk(
                s,
                "/books",
                Map.of(
                        "title",
                        "水边的书屋",
                        "author",
                        "测试作者",
                        "category",
                        "乡土文化",
                        "shelf",
                        "A1",
                        "quantity",
                        2));
    }

    /** 创建一个处于签到时间段的测试场次，seats 用于构造容量边界。 */
    JsonNode newEvent(MockHttpSession s, int seats) throws Exception {
        return postOk(
                s,
                "/events",
                Map.of(
                        "title",
                        "山水与诗歌",
                        "kind",
                        "朗读",
                        "location",
                        "村口",
                        "host",
                        "李老师",
                        "startsAt",
                        db.now().minusMinutes(2),
                        "endsAt",
                        db.now().plusMinutes(60),
                        "capacity",
                        seats));
    }

    long template(String name) {
        return db.one("select id from flow_template where name=?", name).id();
    }

    Map<String, Object> approval(int step, String action) {
        return Map.of("stepNo", step, "action", action, "comment", "处理意见");
    }
}
