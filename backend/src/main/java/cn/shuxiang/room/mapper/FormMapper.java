package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.form.FormDefinitionRequest;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.FormDef;
import cn.shuxiang.room.entity.FormEntry;
import cn.shuxiang.room.mapper.table.FlowTemplateTableMapper;
import cn.shuxiang.room.mapper.table.FormDefTableMapper;
import cn.shuxiang.room.mapper.table.FormEntryTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** FormService 对应的数据访问入口。 */
@Repository
public class FormMapper {
    /** 保存用户填写的答案和提交时的表单内容。 */
    private final FormEntryTableMapper formEntryTable;

    /** 核对表单关联的审批模板是否可用。 */
    private final FlowTemplateTableMapper flowTemplateTable;

    /** 管理表单定义并查询填报记录。 */
    private final FormDefTableMapper formDefTable;

    public FormMapper(
            FormEntryTableMapper formEntryTable,
            FlowTemplateTableMapper flowTemplateTable,
            FormDefTableMapper formDefTable) {
        this.formEntryTable = formEntryTable;
        this.flowTemplateTable = flowTemplateTable;
        this.formDefTable = formDefTable;
    }

    /** 设计者可看草稿，普通用户只能看到已发布的表单。 */
    public List<Row> definitions(boolean editor, long actorId) {
        return formDefTable.definitions(editor, actorId);
    }

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    public FlowTemplate lockTemplate(long id) {
        return flowTemplateTable.lockTemplate(id);
    }

    /** 新增表单定义。 */
    public int insertFormDef(FormDef item) {
        return formDefTable.insert(item);
    }

    /** 保存表单并校验版本。 */
    public int updateDefinition(
            FormDefinitionRequest d, String fields, LocalDateTime now, long id) {
        return formDefTable.update(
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
        return formDefTable.selectOne(
                Wrappers.<FormDef>lambdaQuery().eq(FormDef::getId, id).last("FOR UPDATE"));
    }

    /** 新增填报记录。 */
    public int insertFormEntry(FormEntry item) {
        return formEntryTable.insert(item);
    }

    /** 普通用户只能看自己的填报记录，表单设计者可查看所有人的记录。 */
    public Page<Row> searchEntries(Page<Row> page, boolean editor, long actorId, Long formId) {
        return formEntryTable.searchEntries(page, editor, actorId, formId);
    }
}
