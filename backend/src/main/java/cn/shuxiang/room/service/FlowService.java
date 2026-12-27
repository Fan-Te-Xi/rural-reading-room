package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.flow.DecisionRequest;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 审批模板、流程实例和待办处理。由 FlowController 传入已校验的参数。 */
@Service
public class FlowService {
    private final Store db;
    private final FlowEngine engine;
    private static final String SUMMARY =
            """
select f.id,f.title,f.template_id,f.template_rev,f.flow_name,f.purpose,f.object_id,
    f.step_no,f.nodes,f.assigned_role,f.state,f.initiator_id,f.created_at,f.finished_at,
    u.display_name as initiator,r.label as role_label
from flow_instance f join app_user u on u.id=f.initiator_id
left join app_role r on f.assigned_role=r.code
""";

    public FlowService(Store db, FlowEngine engine) {
        this.db = db;
        this.engine = engine;
    }

    /** 按使用者权限筛出可用于活动、表单或流程管理的模板。 */
    public List<Row> templates(Actor actor) {
        boolean all = actor.can("flow.edit");
        var result =
                db.rows(
                        "select * from flow_template"
                                + (all ? "" : " where enabled=true")
                                + " order by id");
        result.removeIf(
                r ->
                        !all
                                && !actor.can(
                                        r.str("purpose").equals("EVENT")
                                                ? "event.edit"
                                                : "form.edit"));
        result.forEach(r -> r.put("nodes", db.decode(r.str("nodes"))));
        return result;
    }

    /** 列出可承担审核任务的角色，供流程设计器的角色下拉框使用。 */
    public List<Row> roles() {
        var roles = db.rows("select code,label,permissions from app_role order by code");
        roles.removeIf(
                r -> !Arrays.asList(r.str("permissions").split(",")).contains("flow.review"));
        roles.forEach(r -> r.remove("permissions"));
        return roles;
    }

    /** 校验节点和审核角色后保存模板，返回供活动或表单关联的编号。 */
    @Transactional
    public Map<String, Long> create(Actor actor, FlowTemplateRequest t) {
        long id =
                db.insert(
                        "insert into flow_template(name,purpose,nodes,enabled) values(?,?,?,?)",
                        t.name().strip(),
                        t.purpose(),
                        db.encode(engine.validate(t.nodes())),
                        t.enabled());
        db.audit(actor, "新建流程模板", t.name());
        return Map.of("id", id);
    }

    /** 更新模板版本，保留原业务用途。停用前检查是否仍有已发布表单依赖它。 */
    @Transactional
    public void edit(long id, Actor actor, FlowTemplateRequest t) {
        db.one("select id from flow_template where id=? for update", id);
        if (!t.enabled())
            Problem.check(
                    db.count("select count(*) from form_def where flow_id=? and published=true", id)
                            == 0,
                    "有已发布表单正使用该流程，请先停用表单或调整关联");
        db.change(
                "update flow_template set name=?,nodes=?,enabled=?,rev=rev+1 where id=? and rev=?"
                        + " and purpose=?",
                t.name().strip(),
                db.encode(engine.validate(t.nodes())),
                t.enabled(),
                id,
                t.rev(),
                t.purpose());
        db.audit(actor, "修改流程模板", t.name());
    }

    /** 按待办、已办、本人发起或全部可见记录分页。查询条件由后端根据账号和角色决定。 */
    public Store.Page flows(Actor actor, String tab, int page, int size) {
        var args = new ArrayList<Object>();
        String where;
        switch (tab) {
            case "mine" -> {
                where = "f.initiator_id=?";
                args.add(actor.id());
            }
            case "done" -> {
                where =
                        "exists(select 1 from flow_history h where h.instance_id=f.id and"
                                + " h.actor_id=? and h.action in ('APPROVE','REJECT'))";
                args.add(actor.id());
            }
            case "todo" -> {
                if (!actor.can("flow.review")) return new Store.Page(List.of(), 0, page, size);
                // 禁止自审的节点即使分配给本人所在角色，也不计入本人的待办。
                where =
                        "f.state='PENDING' and f.assigned_role=? and (f.initiator_id<>? or"
                                + " f.allow_self=true)";
                Collections.addAll(args, actor.roleCode(), actor.id());
            }
            case "all" -> {
                if (actor.can("flow.edit")) where = "1=1";
                else {
                    where =
                            """
(f.initiator_id=? or (f.assigned_role=? and f.state='PENDING') or exists
(select 1 from flow_history h where h.instance_id=f.id and h.actor_id=?))
""";
                    Collections.addAll(
                            args,
                            actor.id(),
                            actor.can("flow.review") ? actor.roleCode() : "",
                            actor.id());
                }
            }
            default -> throw new Problem(org.springframework.http.HttpStatus.BAD_REQUEST, "未知审批视图");
        }
        Store.Page result =
                db.page(SUMMARY + " where " + where, "f.id desc", page, size, args.toArray());
        result.items().forEach(row -> describe(actor, row));
        return result;
    }

    /** 解码节点快照，并计算当前用户可执行的动作，供页面显示审核和撤回按钮。 */
    private void describe(Actor actor, Row row) {
        var nodes = db.decodeList(row.str("nodes"), FlowEngine.Node.class);
        FlowEngine.Node node = nodes.get((int) row.num("stepNo") - 1);
        row.put("canReview", FlowEngine.canReview(actor, row, node));
        row.put(
                "canWithdraw",
                "PENDING".equals(row.str("state")) && row.num("initiatorId") == actor.id());
        row.put("nodes", nodes);
    }

    /** 先核验访问范围，再返回申请快照及逐步处理记录，防止通过猜测编号读取他人材料。 */
    public Row detail(long id, Actor actor) {
        Row flow = db.one(SUMMARY + " where f.id=?", id);
        describe(actor, flow);
        Problem.allow(
                actor.can("flow.edit")
                        || flow.num("initiatorId") == actor.id()
                        || flow.flag("canReview")
                        || db.count(
                                        "select count(*) from flow_history where instance_id=? and"
                                                + " actor_id=?",
                                        id,
                                        actor.id())
                                > 0);
        flow.put(
                "payload",
                db.decode(
                        db.one("select payload from flow_instance where id=?", id).str("payload")));
        flow.put(
                "history",
                db.rows(
                        """
select h.step_no,h.node_name,h.action,h.comment_text,h.created_at,u.display_name as actor
from flow_history h join app_user u on u.id=h.actor_id where h.instance_id=? order by h.id
""",
                        id));
        return flow;
    }

    /** 接收审批动作，将当前账号、实例编号和预期节点交给引擎统一校验与提交。 */
    public void decide(long id, Actor actor, DecisionRequest d) {
        engine.decide(actor, id, d.stepNo(), d.action(), Text.clean(d.comment()));
    }
}
