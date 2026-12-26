package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;

/** 检查运行时实际使用的架构、数据表、外键和示例关联记录。 */
class SchemaTest extends ApiSupport {
    @Value("${spring.flyway.schemas}")
    String schema;

    /** 列表只检查必需表，允许用户通过生成器在同一架构下继续扩展模块。 */
    @Test
    void oneSchemaForInventoryCirculationEventsAndAdministration() {
        assertThat(db.one("select current_schema as active_schema").get("activeSchema"))
                .isEqualTo(schema);
        var tables =
                db
                        .rows(
                                """
                                select table_name from information_schema.tables
                                where table_schema=? and table_type='BASE TABLE'
                                """,
                                schema)
                        .stream()
                        .map(r -> r.get("tableName").toString())
                        .toList();
        assertThat(tables)
                .containsAll(
                        List.of(
                                "book",
                                "copy",
                                "member",
                                "loan",
                                "reading_event",
                                "signup",
                                "app_role",
                                "app_user",
                                "room_settings",
                                "audit_log",
                                "install_info",
                                "form_def",
                                "form_entry",
                                "flow_template",
                                "flow_instance",
                                "flow_history",
                                "flyway_schema_history"));
        assertThat(
                        db.count(
                                """
                                select count(*) from information_schema.table_constraints
                                where table_schema=? and constraint_type='FOREIGN KEY'
                                """,
                                schema))
                .isGreaterThanOrEqualTo(20);
        assertThat(
                        db.count(
                                """
                                select count(*) from loan l join member m on l.member_id=m.id
                                join copy c on l.copy_id=c.id join book b on c.book_id=b.id
                                """))
                .isPositive();
        assertThat(
                        db.count(
                                """
                                select count(*) from signup s join member m on s.member_id=m.id
                                join reading_event e on s.event_id=e.id
                                """))
                .isPositive();
    }
}
