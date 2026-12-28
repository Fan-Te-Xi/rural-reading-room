package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

/** 用测试库的原始记录核对 MyBatis-Plus 分页、导出和数据权限。 */
@Transactional
class MapperQueryTest extends ApiSupport {
    /** 统计借阅总数并核对翻页，避免把当前页的记录条数当作总数。 */
    @Test
    void loanPageAndExportUseTheSameFilters() throws Exception {
        var admin = login("admin");
        long count = db.count("select count(*) from loan where returned_at is null");
        assertThat(count).isGreaterThan(2);
        var first = getOk(admin, "/loans?state=active&size=2");
        var second = getOk(admin, "/loans?state=active&size=2&page=2");
        assertThat(first.path("total").asLong()).isEqualTo(count);
        assertThat(first.path("items").size()).isEqualTo(2);
        assertThat(second.at("/items/0/id").asLong())
                .isNotEqualTo(first.at("/items/0/id").asLong());
        var csv =
                mvc.perform(get("/api/loans/export").session(admin).param("state", "active"))
                        .andReturn()
                        .getResponse();
        assertThat(csv.getStatus()).isEqualTo(200);
        assertThat(csv.getContentAsString(StandardCharsets.UTF_8).lines().count())
                .isEqualTo(count + 1);
    }

    /** 读者只能看到本人发起或办理过的申请，管理员可以查看全部。 */
    @Test
    void readerCannotSeeOtherPeoplesApprovals() throws Exception {
        var admin = login("admin");
        var reader = login("reader");
        long id = db.one("select id from app_user where username='reader'").id();
        long all = db.count("select count(*) from flow_instance");
        long visible =
                db.count(
                        "select count(*) from flow_instance f where f.initiator_id=? or exists"
                            + " (select 1 from flow_history h where h.instance_id=f.id and"
                            + " h.actor_id=?)",
                        id,
                        id);
        assertThat(all).isGreaterThan(visible);
        assertThat(getOk(admin, "/flows").path("total").asLong()).isEqualTo(all);
        assertThat(getOk(reader, "/flows").path("total").asLong()).isEqualTo(visible);
        assertThat(getOk(reader, "/flows?tab=todo").path("total").asLong()).isZero();
        assertThat(getOk(reader, "/flows?tab=mine").path("total").asLong())
                .isEqualTo(db.count("select count(*) from flow_instance where initiator_id=?", id));
        assertThat(getOk(reader, "/flows?tab=done").path("total").asLong()).isZero();
    }

    /** 日志分页应保留驼峰字段名，搜索中的下划线按普通字符匹配。 */
    @Test
    void auditPageKeepsLogFieldsAndLiteralSearch() throws Exception {
        var admin = login("admin");
        var result = getOk(admin, "/admin/audit?q=登录&size=1");
        assertThat(result.at("/items/0/actorName").asText()).isNotBlank();
        assertThat(result.at("/items/0/createdAt").asText()).isNotBlank();
        assertThat(getOk(admin, "/admin/users?q=adm_n").path("total").asLong()).isZero();
        assertThat(getOk(admin, "/admin/users?q=ADMIN").path("total").asLong()).isEqualTo(1);
    }
}
