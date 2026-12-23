package cn.shuxiang.room;

import cn.shuxiang.room.FlowEngine.Node;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class FlowController {
    private final Store db;
    private final FlowEngine engine;
    static final String TEMPLATE_EDIT = "hasAuthority('flow.edit')";
    private static final String SUMMARY = """
        select f.id,f.title,f.template_id,f.template_rev,f.flow_name,f.purpose,f.object_id,
            f.step_no,f.nodes,f.assigned_role,f.state,f.initiator_id,f.created_at,f.finished_at,
            u.display_name as initiator,r.label as role_label
        from flow_instance f join app_user u on u.id=f.initiator_id
        left join app_role r on f.assigned_role=r.code
        """;
    public FlowController(Store db, FlowEngine engine) { this.db=db; this.engine=engine; }

    public record Template(@NotBlank @Size(max=60) String name, @NotNull @Pattern(regexp="EVENT|FORM") String purpose,
        @NotEmpty @Size(max=10) List<@NotNull @Valid Node> nodes, boolean enabled, Integer rev) {}

    @GetMapping("/flow-templates")
    @PreAuthorize("hasAnyAuthority('event.edit','form.edit','flow.edit')")
    public List<Row> templates(@AuthenticationPrincipal Actor actor) {
        boolean all = actor.can("flow.edit");
        var result = db.rows("select * from flow_template" + (all?"":" where enabled=true") + " order by id");
        result.removeIf(r -> !all && !actor.can(r.str("purpose").equals("EVENT")?"event.edit":"form.edit"));
        result.forEach(r -> r.put("nodes",db.decode(r.str("nodes"))));
        return result;
    }

    @GetMapping("/review-roles")
    @PreAuthorize(TEMPLATE_EDIT)
    public List<Row> roles() {
        var roles = db.rows("select code,label,permissions from app_role order by code");
        roles.removeIf(r -> !Arrays.asList(r.str("permissions").split(",")).contains("flow.review"));
        roles.forEach(r -> r.remove("permissions"));
        return roles;
    }

    @PostMapping("/flow-templates")
    @PreAuthorize(TEMPLATE_EDIT)
    @Transactional
    public Map<String,Long> create(@AuthenticationPrincipal Actor actor,@RequestBody @Valid Template t) {
        long id=db.insert("insert into flow_template(name,purpose,nodes,enabled) values(?,?,?,?)",
            t.name.strip(),t.purpose,db.encode(engine.validate(t.nodes)),t.enabled);
        db.audit(actor,"新建流程模板",t.name);
        return Map.of("id",id);
    }

    @PutMapping("/flow-templates/{id}")
    @PreAuthorize(TEMPLATE_EDIT)
    @Transactional
    public void edit(@PathVariable long id,@AuthenticationPrincipal Actor actor,@RequestBody @Valid Template t) {
        db.one("select id from flow_template where id=? for update",id);
        if (!t.enabled) Problem.check(db.count("select count(*) from form_def where flow_id=? and published=true",id)==0,
            "有已发布表单正使用该流程，请先停用表单或调整关联");
        db.change("update flow_template set name=?,nodes=?,enabled=?,rev=rev+1 where id=? and rev=? and purpose=?",
            t.name.strip(),db.encode(engine.validate(t.nodes)),t.enabled,id,t.rev,t.purpose);
        db.audit(actor,"修改流程模板",t.name);
    }

    @GetMapping("/flows")
    public Store.Page flows(@AuthenticationPrincipal Actor actor,@RequestParam(defaultValue="all") String tab,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        var args = new ArrayList<Object>();
        String where;
        switch (tab) {
            case "mine" -> { where = "f.initiator_id=?"; args.add(actor.id()); }
            case "done" -> {
                where = "exists(select 1 from flow_history h where h.instance_id=f.id and h.actor_id=? and h.action in ('APPROVE','REJECT'))";
                args.add(actor.id());
            }
            case "todo" -> {
                if (!actor.can("flow.review")) return new Store.Page(List.of(),0,page,size);
                // Exclude the submitter from nodes which forbid self-review.
                where = "f.state='PENDING' and f.assigned_role=? and (f.initiator_id<>? or f.allow_self=true)";
                Collections.addAll(args,actor.roleCode(),actor.id());
            }
            case "all" -> {
                if (actor.can("flow.edit")) where = "1=1";
                else {
                    where = """
                        (f.initiator_id=? or (f.assigned_role=? and f.state='PENDING') or exists
                        (select 1 from flow_history h where h.instance_id=f.id and h.actor_id=?))
                        """;
                    Collections.addAll(args,actor.id(),actor.can("flow.review")?actor.roleCode():"",actor.id());
                }
            }
            default -> throw new Problem(org.springframework.http.HttpStatus.BAD_REQUEST,"未知审批视图");
        }
        Store.Page result = db.page(SUMMARY+" where "+where,"f.id desc",page,size,args.toArray());
        result.items().forEach(row -> describe(actor,row));
        return result;
    }

    private void describe(Actor actor, Row row) {
        var nodes = db.decodeList(row.str("nodes"),FlowEngine.Node.class);
        FlowEngine.Node node = nodes.get((int)row.num("stepNo")-1);
        row.put("canReview",FlowEngine.canReview(actor,row,node));
        row.put("canWithdraw","PENDING".equals(row.str("state")) && row.num("initiatorId")==actor.id());
        row.put("nodes",nodes);
    }

    @GetMapping("/flows/{id}")
    public Row detail(@PathVariable long id,@AuthenticationPrincipal Actor actor) {
        Row flow = db.one(SUMMARY + " where f.id=?",id);
        describe(actor,flow);
        Problem.allow(actor.can("flow.edit") || flow.num("initiatorId")==actor.id() || flow.flag("canReview") ||
            db.count("select count(*) from flow_history where instance_id=? and actor_id=?",id,actor.id())>0);
        flow.put("payload",db.decode(db.one("select payload from flow_instance where id=?",id).str("payload")));
        flow.put("history",db.rows("""
            select h.step_no,h.node_name,h.action,h.comment_text,h.created_at,u.display_name as actor
            from flow_history h join app_user u on u.id=h.actor_id where h.instance_id=? order by h.id
            """,id));
        return flow;
    }

    public record Decision(@Min(1) int stepNo,@NotNull @Pattern(regexp="APPROVE|REJECT|WITHDRAW") String action,
                           @Size(max=500) String comment) {}

    @PostMapping("/flows/{id}/decision")
    public void decide(@PathVariable long id,@AuthenticationPrincipal Actor actor,@RequestBody @Valid Decision d) {
        engine.decide(actor,id,d.stepNo,d.action,CatalogController.clean(d.comment));
    }
}
