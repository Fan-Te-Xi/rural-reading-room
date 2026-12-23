package cn.shuxiang.room;

import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A template is copied at start. Later edits never move tasks that are already in flight. */
@Service
public class FlowEngine {
    private final Store db;

    public FlowEngine(Store db) { this.db = db; }
    public record Node(@NotBlank @Size(max=40) String name,
                       @NotBlank @Size(max=32) String role, boolean allowSelf) {}

    List<Node> validate(List<Node> nodes) {
        Problem.check(nodes != null && !nodes.isEmpty() && nodes.size()<=10,"请设置 1 至 10 个审批节点");
        for (Node n:nodes) {
            Row role = db.find("select permissions from app_role where code=?",n.role);
            Problem.check(role != null && Arrays.asList(role.str("permissions").split(",")).contains("flow.review"),
                "节点“" + n.name + "”的角色没有审批权限");
        }
        return nodes;
    }

    @Transactional
    public long start(Actor actor, long templateId, String purpose, long objectId, String title, Object payload) {
        Row template = db.one("select * from flow_template where id=? for update",templateId);
        Problem.check(template.flag("enabled") && purpose.equals(template.str("purpose")),"流程不可用或与业务不匹配");
        var nodes = validate(db.decodeList(template.str("nodes"),Node.class));
        for (Node n:nodes) {
            long eligible = db.count("select count(*) from app_user where active=true and role_code=? and (?=true or id<>?)",
                n.role,n.allowSelf,actor.id());
            Problem.check(eligible>0,"“" + n.name + "”没有可审批的账号，请联系管理员配置");
        }
        long id = db.insert("""
            insert into flow_instance(template_id,template_rev,flow_name,title,purpose,object_id,nodes,
                step_no,assigned_role,state,initiator_id,created_at,payload,allow_self)
            values(?,?,?,?,?,?,?,1,?,'PENDING',?,?,?,?)
            """,templateId,template.num("rev"),template.str("name"),title,purpose,objectId,template.str("nodes"),
            nodes.get(0).role,actor.id(),db.now(),db.encode(payload),nodes.get(0).allowSelf);
        history(id,0,"发起申请","START",actor.id(),"");
        db.audit(actor,"发起审批",title);
        return id;
    }

    private void history(long id,int step,String node,String action,long userId,String comment) {
        db.insert("""
            insert into flow_history(instance_id,step_no,node_name,action,actor_id,comment_text,created_at)
            values(?,?,?,?,?,?,?)
            """,id,step,node,action,userId,comment,db.now());
    }

    static boolean canReview(Actor actor, Row flow, Node node) {
        return actor.can("flow.review") && actor.roleCode().equals(flow.str("assignedRole"))
            && (node.allowSelf || actor.id() != flow.num("initiatorId")) && "PENDING".equals(flow.str("state"));
    }

    @Transactional
    public void decide(Actor actor,long id,int expectedStep,String action,String comment) {
        Row flow = db.one("select * from flow_instance where id=? for update",id);
        int step = (int) flow.num("stepNo");
        if (!flow.str("state").equals("PENDING") || step!=expectedStep) throw Problem.conflict("任务已被处理，请刷新列表");
        var nodes = db.decodeList(flow.str("nodes"), Node.class);
        Node current = nodes.get(step-1);
        if ("WITHDRAW".equals(action)) {
            Problem.allow(actor.id()==flow.num("initiatorId"));
        } else {
            Problem.allow(canReview(actor,flow,current));
            Problem.check(Set.of("APPROVE","REJECT").contains(action),"不支持的审批动作");
            Problem.check(!"REJECT".equals(action) || !comment.isBlank(),"驳回时请填写原因");
        }
        history(id,step,current.name,action,actor.id(),comment);
        if ("APPROVE".equals(action) && step<nodes.size()) {
            db.change("update flow_instance set step_no=?,assigned_role=?,allow_self=? where id=?",
                step+1,nodes.get(step).role,nodes.get(step).allowSelf,id);
        } else {
            String state = switch (action) {
                case "APPROVE" -> "APPROVED";
                case "REJECT" -> "REJECTED";
                default -> "WITHDRAWN";
            };
            finishBusiness(flow,state);
            db.change("update flow_instance set state=?,finished_at=?,assigned_role=null where id=?",state,db.now(),id);
        }
        db.audit(actor,switch(action) {
            case "APPROVE" -> "同意审批";
            case "REJECT" -> "驳回审批";
            default -> "撤回申请";
        },flow.str("title")+" / "+current.name);
    }

    private void finishBusiness(Row flow,String state) {
        long objectId = flow.num("objectId");
        switch (flow.str("purpose")) {
            case "EVENT" -> {
                String target = switch(state) {
                    case "APPROVED" -> "PUBLISHED";
                    case "WITHDRAWN" -> "DRAFT";
                    default -> "REJECTED";
                };
                if (state.equals("APPROVED")) {
                    Row event = db.one("select ends_at from reading_event where id=? for update",objectId);
                    Problem.check(db.now().isBefore(event.time("endsAt")),"活动时间已过，请驳回后调整场次");
                }
                db.change("update reading_event set state=?,rev=rev+1 where id=? and state='PENDING'",target,objectId);
            }
            case "FORM" -> db.change("update form_entry set state=? where id=? and state='PENDING'",state,objectId);
            default -> throw new IllegalStateException("Unknown workflow purpose");
        }
    }
}
