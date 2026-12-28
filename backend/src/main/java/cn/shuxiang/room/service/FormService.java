package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.form.FormDefinitionRequest;
import cn.shuxiang.room.dto.form.FormEntryRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FormSchema.Field;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 动态表单定义与填报。由 FormController 传入已校验的参数。 */
@Service
public class FormService {
    private final Store db;
    private final FlowEngine engine;

    public FormService(Store db, FlowEngine engine) {
        this.db = db;
        this.engine = engine;
    }

    /** 按权限获取表单及关联流程。普通填报人只能选择已经发布的表单。 */
    public List<Row> list(Actor actor) {
        boolean editor = actor.can("form.edit");
        var rows =
                db.rows(
                        """
select f.*,t.name as flow_name,
  (select count(*) from form_entry x where x.form_id=f.id and (?=true or x.creator_id=?)) as entries
from form_def f left join flow_template t on t.id=f.flow_id
where (?=true or f.published=true) order by f.updated_at desc,f.id desc
""",
                        editor,
                        actor.id(),
                        editor);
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
            Row flow =
                    db.one(
                            "select purpose,enabled from flow_template where id=? for update",
                            d.flowId());
            Problem.check(
                    flow.str("purpose").equals("FORM") && (flow.flag("enabled") || !d.published()),
                    "请关联已启用的表单审批流程");
        }
        return db.encode(FormSchema.validate(d.fields()));
    }

    /** 新增表单定义，返回表单主键。只有提交答案时才会生成填报记录。 */
    @Transactional
    public Map<String, Long> create(Actor actor, FormDefinitionRequest d) {
        long id =
                db.insert(
                        """
insert into form_def(name,description,fields_json,flow_id,published,updated_at) values(?,?,?,?,?,?)
""",
                        d.name().strip(),
                        Text.clean(d.description()),
                        validate(d),
                        d.flowId(),
                        d.published(),
                        db.now());
        db.audit(actor, "创建表单", d.name());
        return Map.of("id", id);
    }

    /** 按 rev 更新定义及发布状态，旧填报仍按照各自的字段快照展示。 */
    @Transactional
    public void update(long id, Actor actor, FormDefinitionRequest d) {
        db.change(
                """
update form_def set name=?,description=?,fields_json=?,flow_id=?,published=?,updated_at=?,rev=rev+1
where id=? and rev=?
""",
                d.name().strip(),
                Text.clean(d.description()),
                validate(d),
                d.flowId(),
                d.published(),
                db.now(),
                id,
                d.rev());
        db.audit(actor, d.published() ? "发布表单" : "保存表单草稿", d.name());
    }

    /** 核对版本后保存答案快照。绑定流程时同步创建审批实例，任一环节失败都不保留半份记录。 */
    @Transactional
    public Map<String, Object> fill(long id, Actor actor, FormEntryRequest input) {
        Row form = db.one("select * from form_def where id=? for update", id);
        // 读者填写期间，管理员可能改了题目。版本对不上就请读者重新打开，避免把旧答案填进新问题。
        if (!form.flag("published") || input.rev() != form.num("rev"))
            throw Problem.conflict("该表单已更新或下线，请重新打开表单");
        var fields = db.decodeList(form.str("fieldsJson"), Field.class);
        var answers = FormSchema.answers(fields, input.answers());
        Long flowId = form.optionalId("flowId");
        // 无流程的填报直接留档，有流程的填报须等待最后一个节点处理。
        String state = flowId == null ? "SUBMITTED" : "PENDING";
        // 复制名称、版本与字段定义。表单后续即使改名或删除选项，旧答案仍能按当时的含义展示。
        long entry =
                db.insert(
                        """
insert into form_entry(form_id,form_name,form_rev,fields_json,answers_json,state,creator_id,created_at)
values(?,?,?,?,?,?,?,?)
""",
                        id,
                        form.str("name"),
                        input.rev(),
                        form.str("fieldsJson"),
                        db.encode(answers),
                        state,
                        actor.id(),
                        db.now());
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
                            form.str("name") + " #" + entry,
                            Map.of("fields", fields, "answers", answers, "version", input.rev()));
            result.put("flowId", instance);
        }
        db.audit(actor, "提交表单", form.str("name") + " #" + entry);
        return result;
    }

    /** 分页读取历史填报。表单设计人员可查全部记录，普通用户只可查本人提交的数据。 */
    public Store.Page entries(Actor actor, Long formId, int page, int size) {
        String sql =
                """
select e.*,u.display_name as creator from form_entry e join app_user u on u.id=e.creator_id
where (?=true or e.creator_id=?)
""";
        var args = new ArrayList<Object>(List.of(actor.can("form.edit"), actor.id()));
        if (formId != null) {
            sql += " and e.form_id=?";
            args.add(formId);
        }
        Store.Page data = db.page(sql, "e.id desc", page, size, args.toArray());
        data.items()
                .forEach(
                        r -> {
                            fields(r);
                            r.put("answers", db.decode((String) r.remove("answersJson")));
                        });
        return data;
    }
}
