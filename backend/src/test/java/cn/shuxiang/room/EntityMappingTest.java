package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;

import cn.shuxiang.room.entity.*;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** 用迁移后的表结构验证实体字段，另外复测分页与筛选 SQL。 */
class EntityMappingTest extends ApiSupport {
    @Autowired ApplicationContext context;

    @Test
    void allEntitiesMatchMigratedColumns() {
        check(RoomSettings.class, "room_settings");
        check(Member.class, "member");
        check(Book.class, "book");
        check(Copy.class, "copy");
        check(Loan.class, "loan");
        check(ReadingEvent.class, "reading_event");
        check(Signup.class, "signup");
    }

    /** 这些表由联查或局部字段查询读取。直接检查列名，不为测试单独建实体。 */
    @Test
    void projectionsKeepExpectedColumns() {
        checkColumns("app_role", "code label permissions built_in rev");
        checkColumns(
                "app_user",
                "id username display_name password_hash role_code member_id active auth_version"
                        + " created_at");
        checkColumns("audit_log", "id actor_id actor_name operation target created_at");
        checkColumns(
                "flow_history",
                "id instance_id step_no node_name action actor_id comment_text created_at");
        checkColumns(
                "flow_instance",
                "id template_id template_rev flow_name title purpose object_id nodes step_no"
                        + " assigned_role state initiator_id created_at finished_at payload"
                        + " allow_self");
        checkColumns("flow_template", "id name purpose nodes enabled rev");
        checkColumns(
                "form_def", "id name description fields_json flow_id published rev updated_at");
        checkColumns(
                "form_entry",
                "id form_id form_name form_rev fields_json answers_json state creator_id"
                        + " created_at");
        checkColumns("install_info", "id demo installed_at");
    }

    private void checkColumns(String table, String expected) {
        assertThat(columnsOf(table)).as(table).containsExactlyInAnyOrder(expected.split(" "));
    }

    private Set<String> columnsOf(String table) {
        return db
                .rows(
                        "select column_name from information_schema.columns where"
                                + " table_schema=current_schema and table_name=?",
                        table)
                .stream()
                .map(r -> r.str("columnName"))
                .collect(Collectors.toSet());
    }

    private <T> void check(Class<T> type, String table) {
        // 表名来自本测试固定清单。对实体还要实际读取一行，验证 MyBatis-Plus 的字段映射。
        var fields =
                Arrays.stream(type.getDeclaredFields())
                        .map(
                                c ->
                                        c.getName()
                                                .replaceAll("([A-Z])", "_$1")
                                                .toLowerCase(java.util.Locale.ROOT))
                        .toList();
        assertThat(fields).as(table).containsExactlyInAnyOrderElementsOf(columnsOf(table));
        if (db.count("select count(*) from " + table) > 0) {
            assertThat(type.getAnnotation(TableName.class).value()).isEqualTo(table);
            var mapper =
                    (BaseMapper<?>)
                            context.getBean(
                                    java.beans.Introspector.decapitalize(type.getSimpleName())
                                            + "Mapper");
            long id = db.count("select min(id) from " + table);
            assertThat(mapper.selectById(id)).isInstanceOf(type);
        }
    }

    @Test
    void listFiltersKeepOriginalResponseShape() throws Exception {
        var admin = login("admin");
        for (String path :
                java.util.List.of(
                        "/events?q=阅读",
                        "/members?state=active",
                        "/members?state=disabled",
                        "/books?q=边城",
                        "/loans?state=active",
                        "/admin/users?q=admin")) {
            assertThat(getOk(admin, path).path("items").isArray()).as(path).isTrue();
        }
    }
}
