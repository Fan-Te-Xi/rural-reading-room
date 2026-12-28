package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 活动与表单共用的顺序审批引擎。每次发起都复制节点与业务内容，后来修改模板不会改变在办任务。 */
@Service
public class FlowEngine {
    private final Store db;

    public FlowEngine(Store db) {
        this.db = db;
    }

    /** role 是审批角色代码，allowSelf 决定申请人兼有该角色时能否自审。 */
    public record Node(
            @NotBlank @Size(max = 40) String name,
            @NotBlank @Size(max = 32) String role,
            boolean allowSelf) {}

    /** 每个模板含 1 至 10 个节点。逐一查库确认角色存在且具有 flow.review 权限。 */
    List<Node> validate(List<Node> nodes) {
        Problem.check(nodes != null && !nodes.isEmpty() && nodes.size() <= 10, "请设置 1 至 10 个审批节点");
        for (Node n : nodes) {
            Row role = db.find("select permissions from app_role where code=?", n.role);
            Problem.check(
                    role != null
                            && Arrays.asList(role.str("permissions").split(","))
                                    .contains("flow.review"),
                    "节点“" + n.name + "”的角色没有审批权限");
        }
        return nodes;
    }

    /**
     * 锁定模板并检查各节点能否找到审批人，保存快照并分派第一步。
     *
     * @param actor 申请人，用于判断禁止自审的节点还有没有其他审核人
     * @param templateId 流程模板主键
     * @param purpose EVENT 表示活动发布，FORM 表示在线表单
     * @param objectId 活动编号或填报记录编号，由 purpose 确定所属的表
     * @param title 待办列表中显示的标题
     * @param payload 申请时的业务内容，供审批人复核
     * @return 新建的流程实例编号
     */
    @Transactional
    public long start(
            Actor actor,
            long templateId,
            String purpose,
            long objectId,
            String title,
            Object payload) {
        // 送审时读取并保存当前模板。以后管理员调整审批顺序，已经送审的申请仍沿用旧顺序。
        Row template = db.one("select * from flow_template where id=? for update", templateId);
        Problem.check(
                template.flag("enabled") && purpose.equals(template.str("purpose")),
                "流程不可用或与业务不匹配");
        var nodes = validate(db.decodeList(template.str("nodes"), Node.class));
        for (Node n : nodes) {
            long eligible =
                    db.count(
                            "select count(*) from app_user where active=true and role_code=? and"
                                    + " (?=true or id<>?)",
                            n.role,
                            n.allowSelf,
                            actor.id());
            Problem.check(eligible > 0, "“" + n.name + "”没有可审批的账号，请联系管理员配置");
        }
        long id =
                db.insert(
                        """
insert into flow_instance(template_id,template_rev,flow_name,title,purpose,object_id,nodes,
    step_no,assigned_role,state,initiator_id,created_at,payload,allow_self)
values(?,?,?,?,?,?,?,1,?,'PENDING',?,?,?,?)
""",
                        templateId,
                        template.num("rev"),
                        template.str("name"),
                        title,
                        purpose,
                        objectId,
                        template.str("nodes"),
                        nodes.get(0).role,
                        actor.id(),
                        db.now(),
                        db.encode(payload),
                        nodes.get(0).allowSelf);
        history(id, 0, "发起申请", "START", actor.id(), "");
        db.audit(actor, "发起审批", title);
        return id;
    }

    /** 向 flow_history 追加一条操作。第 0 步表示发起申请，实际审批从第 1 步开始。 */
    private void history(
            long id, int step, String node, String action, long userId, String comment) {
        db.insert(
                """
insert into flow_history(instance_id,step_no,node_name,action,actor_id,comment_text,created_at)
values(?,?,?,?,?,?,?)
""",
                id,
                step,
                node,
                action,
                userId,
                comment,
                db.now());
    }

    /** 审核人必须同时满足权限、当前分派角色、自审规则和待办状态四项条件。 */
    static boolean canReview(Actor actor, Row flow, Node node) {
        return actor.can("flow.review")
                && actor.roleCode().equals(flow.str("assignedRole"))
                && (node.allowSelf || actor.id() != flow.num("initiatorId"))
                && "PENDING".equals(flow.str("state"));
    }

    /** 锁定实例后比对 expectedStep。只有中间节点同意才继续流转，其余情况办结并回写业务记录。 */
    @Transactional
    public void decide(Actor actor, long id, int expectedStep, String action, String comment) {
        Row flow = db.one("select * from flow_instance where id=? for update", id);
        // 先加锁再比对节点号。即使相邻节点属于同一个角色，也不能用旧页面连续审批两次。
        int step = (int) flow.num("stepNo");
        if (!flow.str("state").equals("PENDING") || step != expectedStep)
            throw Problem.conflict("任务已被处理，请刷新列表");
        var nodes = db.decodeList(flow.str("nodes"), Node.class);
        Node current = nodes.get(step - 1);
        if ("WITHDRAW".equals(action)) {
            Problem.allow(actor.id() == flow.num("initiatorId"));
        } else {
            Problem.allow(canReview(actor, flow, current));
            Problem.check(Set.of("APPROVE", "REJECT").contains(action), "不支持的审批动作");
            Problem.check(!"REJECT".equals(action) || !comment.isBlank(), "驳回时请填写原因");
        }
        history(id, step, current.name, action, actor.id(), comment);
        // 节点编号从 1 开始，数组下标从 0 开始。当前编号 step 刚好是下一个节点的数组下标。
        if ("APPROVE".equals(action) && step < nodes.size()) {
            db.change(
                    "update flow_instance set step_no=?,assigned_role=?,allow_self=? where id=?",
                    step + 1,
                    nodes.get(step).role,
                    nodes.get(step).allowSelf,
                    id);
        } else {
            String state =
                    switch (action) {
                        case "APPROVE" -> "APPROVED";
                        case "REJECT" -> "REJECTED";
                        default -> "WITHDRAWN";
                    };
            // 业务回写与流程办结共用事务。若活动过期无法发布，本次审批历史也一并撤销。
            finishBusiness(flow, state);
            db.change(
                    "update flow_instance set state=?,finished_at=?,assigned_role=null where id=?",
                    state,
                    db.now(),
                    id);
        }
        db.audit(
                actor,
                switch (action) {
                    case "APPROVE" -> "同意审批";
                    case "REJECT" -> "驳回审批";
                    default -> "撤回申请";
                },
                flow.str("title") + " / " + current.name);
    }

    /** 把审批终态映射回关联对象。例如活动同意后发布，表单同意后标为已通过，撤回活动则回到草稿。 */
    private void finishBusiness(Row flow, String state) {
        long objectId = flow.num("objectId");
        switch (flow.str("purpose")) {
            case "EVENT" -> {
                String target =
                        switch (state) {
                            case "APPROVED" -> "PUBLISHED";
                            case "WITHDRAWN" -> "DRAFT";
                            default -> "REJECTED";
                        };
                if (state.equals("APPROVED")) {
                    Row event =
                            db.one(
                                    "select ends_at from reading_event where id=? for update",
                                    objectId);
                    Problem.check(db.now().isBefore(event.time("endsAt")), "活动时间已过，请驳回后调整场次");
                }
                db.change(
                        "update reading_event set state=?,rev=rev+1 where id=? and state='PENDING'",
                        target,
                        objectId);
            }
            case "FORM" ->
                    db.change(
                            "update form_entry set state=? where id=? and state='PENDING'",
                            state,
                            objectId);
            default -> throw new IllegalStateException("Unknown workflow purpose");
        }
    }
}
