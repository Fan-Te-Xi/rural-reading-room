package cn.shuxiang.room;

import cn.shuxiang.room.FlowEngine.Node;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AdminController {
    private final Store db;
    private final PasswordEncoder encoder;
    private static final String MANAGE = "hasAuthority('admin.users')";
    private static final Set<String> PROTECTED = Set.of("ADMIN","READER");
    public AdminController(Store db,PasswordEncoder encoder) { this.db=db;this.encoder=encoder; }

    @GetMapping("/settings")
    public Row settings() { return db.settings(); }

    public record Settings(@NotBlank @Size(max=60) String roomName,@Min(1) @Max(365) int loanDays,
        @Min(1) @Max(50) int loanLimit,@Min(0) @Max(10) int renewLimit,boolean blockOverdue,@NotNull Integer rev) {}

    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('admin.settings')")
    @Transactional
    public Row updateSettings(@AuthenticationPrincipal Actor actor,@Valid @RequestBody Settings input) {
        db.change("""
            update room_settings set room_name=?,loan_days=?,loan_limit=?,renew_limit=?,block_overdue=?,rev=rev+1
            where id=1 and rev=?
            """,input.roomName.strip(),input.loanDays,input.loanLimit,input.renewLimit,input.blockOverdue,input.rev);
        db.audit(actor,"更新书屋规则",input.roomName);
        return db.settings();
    }

    @GetMapping("/admin/roles")
    @PreAuthorize(MANAGE)
    public Map<String,Object> roles() {
        var roles = db.rows("select * from app_role order by built_in desc,code");
        for (Row role:roles) role.put("permissions",role.str("permissions").split(","));
        return Map.of("roles",roles,"catalog",Permissions.ALL,"requires",Permissions.REQUIRES);
    }

    public record RoleInput(@NotNull @Pattern(regexp="[A-Z][A-Z0-9_]{1,31}") String code,
        @NotBlank @Size(max=40) String label,@NotEmpty Set<@NotBlank String> permissions,Integer rev) {}

    // Serialize account edits so two changes cannot strand an approval at the same time.
    private void lockAdmin() { db.one("select code from app_role where code='ADMIN' for update"); }

    @PostMapping("/admin/roles")
    @PreAuthorize(MANAGE)
    @Transactional
    public void addRole(@AuthenticationPrincipal Actor actor,@Valid @RequestBody RoleInput r) {
        lockAdmin();
        db.update("insert into app_role(code,label,permissions) values(?,?,?)",r.code,r.label.strip(),Permissions.validate(r.permissions));
        db.audit(actor,"创建角色",r.label);
    }

    @PutMapping("/admin/roles/{code}")
    @PreAuthorize(MANAGE)
    @Transactional
    public void editRole(@PathVariable String code,@AuthenticationPrincipal Actor actor,@Valid @RequestBody RoleInput r) {
        lockAdmin();
        Problem.allow(code.equals(r.code) && !PROTECTED.contains(code));
        String permissions=Permissions.validate(r.permissions);
        if (!r.permissions.contains("flow.review")) {
            for (var row:db.rows("select nodes from flow_template where enabled=true")) {
                Problem.check(db.decodeList(row.str("nodes"),Node.class).stream().noneMatch(n->code.equals(n.role())),
                    "该角色仍在已启用的审批模板中");
            }
        }
        db.change("update app_role set label=?,permissions=?,rev=rev+1 where code=? and rev=?",r.label.strip(),permissions,code,r.rev);
        ensureTasksReachable();
        db.audit(actor,"更新角色权限",r.label);
    }

    private void ensureTasksReachable() {
        for (Row task:db.rows("select initiator_id,step_no,nodes from flow_instance where state='PENDING'")) {
            var nodes = db.decodeList(task.str("nodes"),Node.class);
            for (Node n:nodes.subList((int)task.num("stepNo")-1,nodes.size())) {
                var role = db.one("select permissions from app_role where code=?",n.role());
                boolean valid = Arrays.asList(role.str("permissions").split(",")).contains("flow.review") &&
                    db.count("select count(*) from app_user where role_code=? and active=true and (?=true or id<>?)",
                        n.role(),n.allowSelf(),task.num("initiatorId"))>0;
                Problem.check(valid,"存在依赖此审批人的未完成任务，请先配置其他审批人");
            }
        }
    }

    @GetMapping("/admin/users")
    @PreAuthorize(MANAGE)
    public Store.Page users(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int size) {
        String term=Store.search(q);
        return db.page("""
            select u.id,u.username,u.display_name,u.active,u.role_code,r.label as role_label,u.member_id,
                u.auth_version as rev,u.created_at,m.name as member_name,m.card_no
            from app_user u join app_role r on u.role_code=r.code left join member m on m.id=u.member_id
            where lower(u.username) like ? escape '!' or lower(u.display_name) like ? escape '!'
            ""","u.id",page,size,term,term);
    }

    public record Account(@NotNull @Pattern(regexp="[a-zA-Z0-9_.-]{3,40}") String username,
        @NotBlank @Size(max=40) String displayName,@NotBlank @Size(max=32) String roleCode,
        Long memberId,boolean active,@Size(max=72) String password,Integer rev) {
        void validate(Store db) {
            Problem.check(("READER".equals(roleCode))==(memberId!=null),"仅读者账号需要绑定借阅证");
            if (memberId!=null) Problem.check(db.one("select active from member where id=?",memberId).flag("active"),"该借阅证已停用");
            db.one("select code from app_role where code=?",roleCode);
        }
    }

    @PostMapping("/admin/users")
    @PreAuthorize(MANAGE)
    @Transactional
    public Map<String,Long> addUser(@AuthenticationPrincipal Actor actor,@RequestBody @Valid Account input) {
        lockAdmin();
        input.validate(db);
        AuthController.passwordPolicy(input.password);
        long id=db.insert("""
            insert into app_user(username,display_name,role_code,member_id,password_hash,active,created_at)
            values(?,?,?,?,?,?,?)
            """,input.username.toLowerCase(Locale.ROOT),input.displayName.strip(),input.roleCode,input.memberId,
            encoder.encode(input.password),input.active,db.now());
        db.audit(actor,"新建账号",input.username);
        return Map.of("id",id);
    }

    @PutMapping("/admin/users/{id}")
    @PreAuthorize(MANAGE)
    @Transactional
    public void editUser(@PathVariable long id,@AuthenticationPrincipal Actor actor,@RequestBody @Valid Account input) {
        lockAdmin();
        Problem.check(id!=actor.id(),"不能在此修改自己的账号，请通过个人菜单修改密码");
        input.validate(db);
        String reset = null;
        if (input.password!=null && !input.password.isEmpty()) {
            AuthController.passwordPolicy(input.password);
            reset=encoder.encode(input.password);
        }
        db.change("""
            update app_user set display_name=?,role_code=?,member_id=?,active=?,password_hash=coalesce(?,password_hash),
                auth_version=auth_version+1 where id=? and auth_version=? and username=?
            """,input.displayName.strip(),input.roleCode,input.memberId,input.active,reset,id,input.rev,input.username);
        ensureTasksReachable();
        db.audit(actor,reset==null?"更新账号":"更新账号并重置密码",input.username);
    }

    @GetMapping("/admin/audit")
    @PreAuthorize("hasAuthority('audit.read')")
    public Store.Page audit(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="12") int size) {
        String term=Store.search(q);
        return db.page("""
            select * from audit_log where lower(operation) like ? escape '!' or lower(actor_name) like ? escape '!'
            or lower(target) like ? escape '!'
            ""","id desc",page,size,term,term,term);
    }
}
