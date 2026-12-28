package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.FormSchema;
import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.form.FormDefinitionRequest;
import cn.shuxiang.room.dto.form.FormEntryRequest;
import cn.shuxiang.room.dto.form.FormFieldDTO;
import cn.shuxiang.room.entity.FormDef;
import cn.shuxiang.room.entity.FormEntry;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.FlowMapper;
import cn.shuxiang.room.mapper.FormEntryMapper;
import cn.shuxiang.room.mapper.FormMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FlowEngineService;
import cn.shuxiang.room.service.FormService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 动态表单定义与填报。由 FormController 传入已校验的参数。 */
@Service
public class FormServiceImpl implements FormService {
    /** 保存用户填写的答案和提交时的表单内容。 */
    private final FormEntryMapper entries;

    /** 核对表单关联的审批模板是否可用。 */
    private final FlowMapper templates;

    /** 转换表单数据、获取提交时间并记录操作日志。 */
    private final RoomSupport db;

    /** 管理表单定义并查询填报记录。 */
    private final FormMapper mapper;

    /** 为需要审批的填报记录发起审批。 */
    private final FlowEngineService engine;

    public FormServiceImpl(
            FormEntryMapper entries,
            FlowMapper templates,
            FormMapper mapper,
            RoomSupport db,
            FlowEngineService engine) {
        this.entries = entries;
        this.templates = templates;

        this.mapper = mapper;
        this.db = db;
        this.engine = engine;
    }

    /** 按权限获取表单及关联流程。普通填报人只能选择已经发布的表单。 */
    @Override
    public List<Row> list(Actor actor) {
        boolean editor = actor.can("form.edit");
        var rows = mapper.definitions(editor, actor.id());
        rows.forEach(this::fields);
        return rows;
    }

    /** 把数据库中的字段 JSON 转为浏览器可直接渲染的字段数组。 */
    private void fields(Row r) {
        r.put("fields", db.decode((String) r.remove("fieldsJson")));
    }

    /** 校验关联流程及字段结构，确保选择的模板可用于表单，返回可持久化的字段 JSON。 */
    private String validate(FormDefinitionRequest d) {
        if (d.flowId() != null) {
            var flow = Problem.require(templates.lockTemplate(d.flowId()));
            Problem.check(
                    flow.getPurpose().equals("FORM") && (flow.getEnabled() || !d.published()),
                    "请关联已启用的表单审批流程");
        }
        return db.encode(FormSchema.validate(d.fields()));
    }

    /** 新增表单定义，返回表单主键。只有提交答案时才会生成填报记录。 */
    @Transactional
    @Override
    public Map<String, Long> create(Actor actor, FormDefinitionRequest d) {
        FormDef form = new FormDef();
        form.setName(d.name().strip());
        form.setDescription(Text.clean(d.description()));
        form.setFieldsJson(validate(d));
        form.setFlowId(d.flowId());
        form.setPublished(d.published());
        form.setUpdatedAt(db.now());
        Problem.changed(mapper.insert(form));
        long id = form.getId();
        db.audit(actor, "创建表单", d.name());
        return Map.of("id", id);
    }

    /** 按 rev 更新定义及发布状态，旧填报仍按照各自的字段快照展示。 */
    @Transactional
    @Override
    public void update(long id, Actor actor, FormDefinitionRequest d) {
        Problem.changed(
                mapper.update(
                        Wrappers.<FormDef>lambdaUpdate()
                                .set(FormDef::getName, d.name().strip())
                                .set(FormDef::getDescription, Text.clean(d.description()))
                                .set(FormDef::getFieldsJson, validate(d))
                                .set(FormDef::getFlowId, d.flowId())
                                .set(FormDef::getPublished, d.published())
                                .set(FormDef::getUpdatedAt, db.now())
                                .setIncrBy(FormDef::getRev, 1)
                                .eq(FormDef::getId, id)
                                .eq(FormDef::getRev, d.rev())));
        db.audit(actor, d.published() ? "发布表单" : "保存表单草稿", d.name());
    }

    /** 核对版本后保存答案快照。绑定流程时同步创建审批实例，任一环节失败都不保留半份记录。 */
    @Transactional
    @Override
    public Map<String, Object> fill(long id, Actor actor, FormEntryRequest input) {
        FormDef form =
                Problem.require(
                        mapper.selectOne(
                                Wrappers.<FormDef>lambdaQuery()
                                        .eq(FormDef::getId, id)
                                        .last("FOR UPDATE")));
        // 读者填写期间，管理员可能改了题目。版本对不上就请读者重新打开，避免把旧答案填进新问题。
        if (!form.getPublished() || !form.getRev().equals(input.rev()))
            throw Problem.conflict("该表单已更新或下线，请重新打开表单");
        var fields = db.decodeList(form.getFieldsJson(), FormFieldDTO.class);
        var answers = FormSchema.answers(fields, input.answers());
        Long flowId = form.getFlowId();
        // 无流程的填报直接留档，有流程的填报须等待最后一个节点处理。
        String state = flowId == null ? "SUBMITTED" : "PENDING";
        // 复制名称、版本与字段定义。表单后续即使改名或删除选项，旧答案仍能按当时的含义展示。
        FormEntry submission = new FormEntry();
        submission.setFormId(id);
        submission.setFormName(form.getName());
        submission.setFormRev(form.getRev());
        submission.setFieldsJson(form.getFieldsJson());
        submission.setAnswersJson(db.encode(answers));
        submission.setState(state);
        submission.setCreatorId(actor.id());
        submission.setCreatedAt(db.now());
        Problem.changed(entries.insert(submission));
        long entry = submission.getId();
        var result = new LinkedHashMap<String, Object>();
        result.put("id", entry);
        result.put("state", state);
        if (flowId != null) {
            long instance =
                    engine.start(
                            actor,
                            flowId,
                            "FORM",
                            entry,
                            form.getName() + " #" + entry,
                            Map.of("fields", fields, "answers", answers, "version", input.rev()));
            result.put("flowId", instance);
        }
        db.audit(actor, "提交表单", form.getName() + " #" + entry);
        return result;
    }

    /** 分页读取历史填报。表单设计人员可查全部记录，普通用户只可查本人提交的数据。 */
    @Override
    public PageResult entries(Actor actor, Long formId, int page, int size) {
        PageResult data =
                PageResult.from(
                        entries.searchEntries(
                                PageResult.request(page, size),
                                actor.can("form.edit"),
                                actor.id(),
                                formId));
        data.items()
                .forEach(
                        r -> {
                            fields(r);
                            r.put("answers", db.decode((String) r.remove("answersJson")));
                        });
        return data;
    }
}
