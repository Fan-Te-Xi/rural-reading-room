package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import java.util.*;
import java.util.concurrent.*;

/** 用两次并发请求复现最后一本书和最后一个名额的竞争，验证只有一方能成功。 */
class ConcurrencyTest extends ApiSupport {
    int send(MockHttpSession session, String path, Object body) throws Exception {
        return mvc.perform(
                        post("/api" + path)
                                .session(session)
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(db.encode(body)))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private List<Integer> race(Callable<Integer> a, Callable<Integer> b) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            var f1 =
                    pool.submit(
                            () -> {
                                start.await(10, TimeUnit.SECONDS);
                                return a.call();
                            });
            var f2 =
                    pool.submit(
                            () -> {
                                start.await(10, TimeUnit.SECONDS);
                                return b.call();
                            });
            return List.of(f1.get(20, TimeUnit.SECONDS), f2.get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    /** 对同一馆藏码并发借出，验证仅能生成一笔有效在借记录。 */
    @Test
    void onlyOneCheckoutForPhysicalCopy() throws Exception {
        var a = login("admin");
        var b = login("librarian");
        String prefix = UUID.randomUUID().toString().substring(0, 8);
        member(a, prefix + "1");
        member(a, prefix + "2");
        var book = newBook(a);
        String code = book.at("/copies/0/barcode").asText();
        var statuses =
                race(
                        () -> send(a, "/loans", Map.of("cardNo", prefix + "1", "barcode", code)),
                        () -> send(b, "/loans", Map.of("cardNo", prefix + "2", "barcode", code)));
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(
                        db.count(
                                "select count(*) from loan where open_copy_id=?",
                                book.at("/copies/0/id").asLong()))
                .isOne();
    }

    /** 让不同读者同时申请最后一个席位，核验最终报名人数没有超过上限。 */
    @Test
    void finalSeatCannotBeOversold() throws Exception {
        var a = login("admin");
        var b = login("librarian");
        long event = newEvent(a, 1).get("id").asLong();
        String prefix = UUID.randomUUID().toString().substring(0, 8);
        long m1 = member(a, prefix + "1"), m2 = member(b, prefix + "2");
        var flow =
                postOk(
                        a,
                        "/events/" + event + "/submit",
                        Map.of("flowId", template("阅读活动发布审批"), "rev", 0));
        postOk(a, "/flows/" + flow.get("flowId").asLong() + "/decision", approval(1, "APPROVE"));
        String path = "/events/" + event + "/signups";
        var statuses =
                race(
                        () -> send(a, path, Map.of("memberId", m1)),
                        () -> send(b, path, Map.of("memberId", m2)));
        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(db.count("select count(*) from signup where event_id=?", event)).isOne();
    }
}
