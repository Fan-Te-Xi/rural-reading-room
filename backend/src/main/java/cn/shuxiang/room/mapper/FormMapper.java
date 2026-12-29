package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.form.FormDefinitionRequest;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.FormDef;
import cn.shuxiang.room.entity.FormEntry;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** FormService 对应的数据访问入口。 */
@Repository
public class FormMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public FormMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 设计者可看草稿，普通用户只能看到已发布的表单。 */
    public List<Row> definitions(boolean editor, long actorId) {
        var query =
                Wrappers.<FormDef>query()
                        .eq(!editor, "f.published", true)
                        .orderByDesc("f.updated_at", "f.id");
        return sql.rows(
                "FormMapper.withCounts", null, query, Map.of("editor", editor, "actorId", actorId));
    }

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    public FlowTemplate lockTemplate(long id) {
        return sql.selectOne(
                FlowTemplate.class,
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(FlowTemplate::getId, id)
                        .last("FOR UPDATE"));
    }

    /** 新增表单定义。 */
    public int insertFormDef(FormDef item) {
        return sql.insert(item);
    }

    /** 保存表单并校验版本。 */
    public int updateDefinition(
            FormDefinitionRequest d, String fields, LocalDateTime now, long id) {
        return sql.update(
                FormDef.class,
                Wrappers.<FormDef>lambdaUpdate()
                        .set(FormDef::getName, d.name().strip())
                        .set(FormDef::getDescription, Text.clean(d.description()))
                        .set(FormDef::getFieldsJson, fields)
                        .set(FormDef::getFlowId, d.flowId())
                        .set(FormDef::getPublished, d.published())
                        .set(FormDef::getUpdatedAt, now)
                        .setIncrBy(FormDef::getRev, 1)
                        .eq(FormDef::getId, id)
                        .eq(FormDef::getRev, d.rev()));
    }

    /** 提交前锁定表单定义。 */
    public FormDef lockDefinition(long id) {
        return sql.selectOne(
                FormDef.class,
                Wrappers.<FormDef>lambdaQuery().eq(FormDef::getId, id).last("FOR UPDATE"));
    }

    /** 新增填报记录。 */
    public int insertFormEntry(FormEntry item) {
        return sql.insert(item);
    }

    /** 普通用户只能看自己的填报记录，表单设计者可查看所有人的记录。 */
    public Page<Row> searchEntries(Page<Row> page, boolean editor, long actorId, Long formId) {
        var query =
                Wrappers.<FormEntry>query()
                        .eq(!editor, "e.creator_id", actorId)
                        .eq(formId != null, "e.form_id", formId)
                        .orderByDesc("e.id");
        page.setRecords(sql.rows("FormMapper.withCreator", page, query, Map.of()));
        return page;
    }
}
