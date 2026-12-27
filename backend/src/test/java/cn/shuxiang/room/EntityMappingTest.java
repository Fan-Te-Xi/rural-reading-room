package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;

import cn.shuxiang.room.entity.*;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** 用迁移后的表结构验证实体字段，另外复测分页与筛选 SQL。 */
class EntityMappingTest extends ApiSupport {
    @Test
    void allEntitiesMatchMigratedColumns() {
        check(RoomSettings.class, "room_settings");
        check(AppRole.class, "app_role");
        check(Member.class, "member");
        check(AppUser.class, "app_user");
        check(AuditLog.class, "audit_log");
        check(Book.class, "book");
        check(Copy.class, "copy");
        check(Loan.class, "loan");
        check(ReadingEvent.class, "reading_event");
        check(Signup.class, "signup");
        check(FlowTemplate.class, "flow_template");
        check(FormDef.class, "form_def");
        check(FormEntry.class, "form_entry");
        check(FlowInstance.class, "flow_instance");
        check(FlowHistory.class, "flow_history");
        check(InstallInfo.class, "install_info");
    }

    private <T> void check(Class<T> type, String table) {
        // 表名来自本测试固定清单，外部参数不能指定表名。
        Set<String> columns =
                db
                        .rows(
                                "select column_name from information_schema.columns where"
                                    + " table_schema=current_schema and table_name=?",
                                table)
                        .stream()
                        .map(r -> r.str("columnName"))
                        .collect(Collectors.toSet());
        var fields =
                Arrays.stream(type.getRecordComponents())
                        .map(
                                c ->
                                        c.getName()
                                                .replaceAll("([A-Z])", "_$1")
                                                .toLowerCase(java.util.Locale.ROOT))
                        .toList();
        assertThat(fields).as(table).containsExactlyInAnyOrderElementsOf(columns);
        if (db.count("select count(*) from " + table) > 0)
            assertThat(db.entity(type, "select * from " + table + " limit 1")).isInstanceOf(type);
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
