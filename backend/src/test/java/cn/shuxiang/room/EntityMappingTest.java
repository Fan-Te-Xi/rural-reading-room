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

    /** 账号、表单、流程和配置也要用真实的 MyBatis-Plus 映射查询。 */
    @Test
    void platformEntitiesMatchMigratedColumns() {
        check(AppRole.class, "app_role");
        check(AppUser.class, "app_user");
        check(AuditLog.class, "audit_log");
        check(FlowHistory.class, "flow_history");
        check(FlowInstance.class, "flow_instance");
        check(FlowTemplate.class, "flow_template");
        check(FormDef.class, "form_def");
        check(FormEntry.class, "form_entry");
        check(InstallInfo.class, "install_info");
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
        assertThat(type.getAnnotation(TableName.class).value()).isEqualTo(table);
        var mapper =
                (BaseMapper<?>)
                        context.getBeanProvider(
                                        org.springframework.core.ResolvableType
                                                .forClassWithGenerics(BaseMapper.class, type))
                                .getObject();
        var rows = mapper.selectList(null);
        assertThat(rows).hasSize((int) db.count("select count(*) from " + table));
        assertThat(rows).allSatisfy(row -> assertThat(row).isInstanceOf(type));
        if (type == AppUser.class)
            rows.forEach(row -> assertThat(((AppUser) row).getPasswordHash()).isNull());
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
