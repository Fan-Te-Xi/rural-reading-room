package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.auth.LoginRequest;
import cn.shuxiang.room.dto.auth.PasswordRequest;

import org.junit.jupiter.api.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** 从 HTTP 入口核验借还、审批、权限与统计。除响应外，还要检查后续查询能否看到正确结果。 */
@Transactional
class BusinessTest extends ApiSupport {
    /** 演示 WRITE_ONLY 的两面。服务端能收到输入，但响应 JSON 不能把原密码或新密码带回页面。 */
    @Test
    void passwordFieldsAreOnlyAcceptedAsInput() throws Exception {
        var login =
                json.readValue(
                        "{\"username\":\"reader\",\"password\":\"sample\"}", LoginRequest.class);
        assertThat(login.password()).isEqualTo("sample");
        assertThat(json.writeValueAsString(login)).isEqualTo("{\"username\":\"reader\"}");
        var change =
                json.readValue("{\"current\":\"old\",\"next\":\"new\"}", PasswordRequest.class);
        assertThat(change.current()).isEqualTo("old");
        assertThat(change.next()).isEqualTo("new");
        assertThat(json.writeValueAsString(change)).isEqualTo("{}");
        var account = json.readValue("{\"password\":\"sample\"}", AccountRequest.class);
        assertThat(account.password()).isEqualTo("sample");
        assertThat(json.readTree(json.writeValueAsBytes(account)).has("password")).isFalse();
    }

    /** 检查成功、无返回值和安全过滤器拒绝请求时的统一 JSON 格式。 */
    @Test
    void resultEnvelopeCoversHealthLogoutAndCsrf() throws Exception {
        assertThat(getOk(null, "/health").path("status").asText()).isEqualTo("UP");
        assertThat(postOk(login("admin"), "/auth/logout", null).isNull()).isTrue();
        var denied = mvc.perform(post("/api/auth/login")).andReturn().getResponse();
        var error = json.readTree(denied.getContentAsByteArray());
        assertThat(denied.getStatus()).isEqualTo(403);
        assertThat(error.path("code").asInt()).isEqualTo(403);
        assertThat(error.path("status").asText()).isEqualTo("error");
        assertThat(error.path("message").asText()).isNotBlank();
        assertThat(error.path("data").isNull()).isTrue();
    }

    /** 比较匿名、缺少令牌以及角色权限不足的请求，确保服务端拒绝越权操作。 */
    @Test
    void csrfAuthenticationAndAccessBoundaries() throws Exception {
        call(null, get("/api/books"), null, 401);
        assertThat(mvc.perform(post("/api/auth/login")).andReturn().getResponse().getStatus())
                .isEqualTo(403);
        var staff = login("volunteer");
        getOk(staff, "/books");
        call(
                staff,
                post("/api/books"),
                Map.of("title", "书", "author", "甲", "category", "其他", "shelf", "A"),
                403);
        call(staff, get("/api/admin/users"), null, 403);
        call(staff, get("/api/loans"), null, 403);
        var reader = login("reader");
        assertThat(getOk(reader, "/self/loans").get("items"))
                .isNotEmpty()
                .allMatch(n -> n.get("cardNo").asText().equals("QH0001"));
        call(reader, get("/api/loans"), null, 403);
        call(reader, get("/api/flows/1"), null, 403);
        call(reader, get("/api/members"), null, 403);
        call(reader, get("/api/events/8/signups"), null, 403);
        assertThat(getOk(reader, "/entries").get("total").asInt()).isZero();
        assertThat(getOk(reader, "/events").get("items"))
                .allMatch(e -> !e.get("state").asText().equals("PENDING"));
        assertThat(getOk(reader, "/auth/session").toString()).doesNotContain("passwordHash");
    }

    /** 借出、续借和归还后核对借阅单及复本状态，验证库存不会重复增减。 */
    @Test
    void checkoutRenewReturnKeepsInventoryConsistent() throws Exception {
        var s = login("admin");
        var membersId = member(s, "TEST-A");
        var book = newBook(s);
        String barcode = book.at("/copies/0/barcode").asText();
        String path = "/books/" + book.get("id").asLong();
        var input = Map.of("cardNo", "test-a", "barcode", barcode);
        JsonNodeHolder loan = new JsonNodeHolder(postOk(s, "/loans", input).get("id").asLong());
        assertThat(getOk(s, path).get("available").asInt()).isOne();
        call(s, post("/api/loans"), input, 409);
        call(login("reader"), post("/api/loans/" + loan.id + "/renew"), Map.of("renewed", 0), 403);
        var renewed = postOk(s, "/loans/" + loan.id + "/renew", Map.of("renewed", 0));
        assertThat(renewed.get("dueDate").asText()).isEqualTo(db.today().plusDays(60).toString());
        call(s, post("/api/loans/" + loan.id + "/renew"), Map.of("renewed", 1), 400);
        postOk(s, "/loans/" + loan.id + "/return", null);
        call(s, post("/api/loans/" + loan.id + "/return"), null, 409);
        assertThat(getOk(s, path).get("available").asInt()).isEqualTo(2);
        assertThat(
                        getOk(s, "/loans?memberId=" + membersId + "&state=returned")
                                .get("total")
                                .asInt())
                .isOne();
        postOk(s, "/loans", input);
    }

    record JsonNodeHolder(long id) {}

    /** 构造借阅上限和逾期场景，验证限制新借时读者仍然能归还图书。 */
    @Test
    void limitAndDelinquencyOnlyBlockNewCheckouts() throws Exception {
        var staff = login("admin");
        member(staff, "TEST-B");
        var book = newBook(staff);
        db.change("update room_settings set loan_limit=1 where id=1");
        long loan =
                postOk(
                                staff,
                                "/loans",
                                Map.of(
                                        "cardNo",
                                        "TEST-B",
                                        "barcode",
                                        book.at("/copies/0/barcode").asText()))
                        .get("id")
                        .asLong();
        var second = Map.of("cardNo", "TEST-B", "barcode", book.at("/copies/1/barcode").asText());
        call(staff, post("/api/loans"), second, 400);
        db.change("update room_settings set loan_limit=5 where id=1");
        db.change("update loan set due_date=? where id=?", db.today().minusDays(1), loan);
        call(staff, post("/api/loans"), second, 400);
        call(staff, post("/api/loans/" + loan + "/renew"), Map.of("renewed", 0), 400);
        postOk(staff, "/loans/" + loan + "/return", null);
        postOk(staff, "/loans", second);
    }

    /** 用不同角色依次审核活动，验证通过后的报名与签到行为。 */
    @Test
    void twoApprovalsPublishingEnrollmentAndAttendance() throws Exception {
        var admin = login("admin");
        var staff = login("librarian");
        var reader = login("reader");
        var event = newEvent(admin, 1);
        String base = "/events/" + event.get("id").asLong();
        long template = template("阅读活动两级审批");
        var sent = postOk(admin, base + "/submit", Map.of("flowId", template, "rev", 0));
        String flow = "/flows/" + sent.get("flowId").asLong();
        call(reader, post("/api" + base + "/signups"), Map.of(), 400);
        call(admin, post("/api" + flow + "/decision"), approval(1, "APPROVE"), 403);
        postOk(staff, flow + "/decision", approval(1, "APPROVE"));
        call(staff, post("/api" + flow + "/decision"), approval(1, "APPROVE"), 409);
        postOk(admin, flow + "/decision", approval(2, "APPROVE"));
        assertThat(getOk(admin, flow).get("history").size()).isEqualTo(3);
        long myId = getOk(reader, "/auth/session").at("/user/memberId").asLong();
        call(reader, post("/api" + base + "/signups"), Map.of("memberId", myId + 1), 403);
        postOk(reader, base + "/signups", Map.of());
        call(reader, post("/api" + base + "/signups"), Map.of(), 409);
        call(admin, post("/api" + base + "/signups"), Map.of("memberId", myId + 1), 409);
        call(reader, delete("/api" + base + "/signups/" + myId), null, 200);
        postOk(reader, base + "/signups", Map.of());
        postOk(staff, base + "/signups/" + myId + "/check-in", null);
        call(staff, post("/api" + base + "/signups/" + myId + "/check-in"), null, 409);
        call(reader, delete("/api" + base + "/signups/" + myId), null, 409);
        assertThat(getOk(staff, base + "/signups").get(0).hasNonNull("checkedAt")).isTrue();
        postOk(admin, base + "/finish", null);
        call(reader, post("/api" + base + "/signups"), Map.of(), 400);
    }

    /** 修改定义后查看旧申请，检查审批快照、驳回和撤回记录。 */
    @Test
    void snapshotsRejectAndWithdrawRemainTraceable() throws Exception {
        var a = login("admin");
        var r = login("reader");
        long template = template("书屋事务审批");
        var def = new LinkedHashMap<String, Object>();
        def.put("name", "图书添置测试");
        def.put("published", true);
        def.put("flowId", template);
        def.put(
                "fields",
                List.of(
                        Map.of(
                                "key",
                                "color",
                                "label",
                                "封面",
                                "type",
                                "select",
                                "options",
                                List.of("红", "绿"),
                                "required",
                                true)));
        long id = postOk(a, "/forms", def).get("id").asLong();
        String path = "/forms/" + id + "/entries";
        call(r, post("/api" + path), Map.of("rev", 1, "answers", Map.of("color", "黑")), 400);
        call(
                r,
                post("/api" + path),
                Map.of("rev", 1, "answers", Map.of("color", "红", "admin", "x")),
                400);
        var valid = Map.of("rev", 1, "answers", Map.of("color", "绿"));
        long first = postOk(r, path, valid).get("flowId").asLong();
        long second = postOk(r, path, valid).get("flowId").asLong();
        def.put("rev", 1);
        def.put("name", "新书入库测试");
        call(a, put("/api/forms/" + id), def, 200);
        call(r, post("/api" + path), valid, 409);
        call(
                a,
                post("/api/flows/" + first + "/decision"),
                Map.of("action", "REJECT", "stepNo", 1),
                400);
        postOk(a, "/flows/" + first + "/decision", approval(1, "REJECT"));
        postOk(r, "/flows/" + second + "/decision", approval(1, "WITHDRAW"));
        var history = getOk(r, "/entries?formId=" + id);
        assertThat(history.at("/items/0/state").asText()).isEqualTo("WITHDRAWN");
        assertThat(history.at("/items/1/state").asText()).isEqualTo("REJECTED");
        assertThat(history.at("/items/1/formName").asText()).isEqualTo("图书添置测试");
        assertThat(getOk(r, "/flows/" + first).at("/payload/answers/color").asText())
                .isEqualTo("绿");
    }

    /** 改密后，其他浏览器的旧会话和原密码都应失效。 */
    @Test
    void passwordUpdateInvalidatesOtherSessions() throws Exception {
        var first = login("librarian");
        var other = login("librarian");
        String next = "Library-test-2026";
        call(first, post("/api/auth/password"), Map.of("current", "qh110", "next", next), 200);
        call(other, get("/api/books"), null, 401);
        call(
                null,
                post("/api/auth/login"),
                Map.of("username", "librarian", "password", "qh110"),
                401);
        var actor =
                call(
                        null,
                        post("/api/auth/login"),
                        Map.of("username", "librarian", "password", next),
                        200);
        assertThat(actor.path("username").asText()).isEqualTo("librarian");
        assertThat(actor.has("passwordHash")).isFalse();
    }

    /** 借阅证一旦停用，旧会话和重新登录都无法继续访问读者数据。 */
    @Test
    void disabledMemberCannotSignInOrRestoreSession() throws Exception {
        var reader = login("reader");
        db.update(
                "update member set active=false where id=(select member_id from app_user where"
                    + " username='reader')");
        call(reader, get("/api/inbox"), null, 401);
        call(null, post("/api/auth/login"), Map.of("username", "reader", "password", "qh110"), 401);
    }

    /** 保留旧会话后停用账号，验证下一次请求就会失去访问权。 */
    @Test
    void revokingAccountInvalidatesExistingSession() throws Exception {
        var a = login("admin");
        var v = login("volunteer");
        var user = db.one("select id,auth_version from app_user where username='volunteer'");
        call(
                a,
                put("/api/admin/users/" + user.id()),
                Map.of(
                        "username",
                        "volunteer",
                        "displayName",
                        "志愿者",
                        "active",
                        false,
                        "roleCode",
                        "VOLUNTEER",
                        "rev",
                        user.num("authVersion")),
                200);
        call(v, get("/api/books"), null, 401);
        assertThat(getOk(a, "/admin/users").toString()).doesNotContain("password", "Password");
    }

    /** 比较统计返回值、真实库存和书屋本地日期。 */
    @Test
    void boardMatchesInventoryAndUsesRoomClock() throws Exception {
        var a = login("admin");
        var data = getOk(a, "/dashboard?days=14");
        assertThat(data.get("trend").size()).isEqualTo(14);
        assertThat(LocalDate.parse(data.at("/trend/13/date").asText())).isEqualTo(db.today());
        assertThat(data.get("loans").asLong())
                .isEqualTo(db.count("select count(*) from copy where state='ON_LOAN'"));
        assertThat(data.get("overdue").asLong())
                .isEqualTo(getOk(a, "/loans?state=overdue").get("total").asLong());
    }
}
