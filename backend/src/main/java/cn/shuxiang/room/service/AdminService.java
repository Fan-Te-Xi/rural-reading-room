package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.admin.RoleRequest;
import cn.shuxiang.room.dto.admin.SettingsRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.security.Permissions;
import cn.shuxiang.room.service.FlowEngine.Node;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 书屋设置、角色授权和账号维护。由 AdminController 传入已校验的参数。 */
@Service
public class AdminService {
    private final Store db;
    private final PasswordEncoder encoder;
    private static final Set<String> PROTECTED = Set.of("ADMIN", "READER");

    public AdminService(Store db, PasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    /** 读取唯一的书屋设置。前端用它预览应还日，借出时后端会再读一次。 */
    public Row settings() {
        return db.settings();
    }

    /** 按版本号更新借阅规则。规则只参与后续操作，已有借阅单的应还日期保留。 */
    @Transactional
    public Row updateSettings(Actor actor, SettingsRequest input) {
        db.change(
                """
update room_settings set room_name=?,loan_days=?,loan_limit=?,renew_limit=?,block_overdue=?,rev=rev+1
where id=1 and rev=?
""",
                input.roomName().strip(),
                input.loanDays(),
                input.loanLimit(),
                input.renewLimit(),
                input.blockOverdue(),
                input.rev());
        db.audit(actor, "更新书屋规则", input.roomName());
        return db.settings();
    }

    /** 返回角色、可分配权限及其依赖关系，供前端绘制角色编辑表单。 */
    public Map<String, Object> roles() {
        var roles = db.rows("select * from app_role order by built_in desc,code");
        for (Row role : roles) role.put("permissions", role.str("permissions").split(","));
        return Map.of("roles", roles, "catalog", Permissions.ALL, "requires", Permissions.REQUIRES);
    }

    /** 用管理员角色记录作为公共锁，避免两个管理员同时撤销同一审批角色的最后两个账号。 */
    private void lockAdmin() {
        db.one("select code from app_role where code='ADMIN' for update");
    }

    /** 校验权限代码和依赖项后新增自定义角色，同时记录操作者。 */
    @Transactional
    public void addRole(Actor actor, RoleRequest r) {
        lockAdmin();
        db.update(
                "insert into app_role(code,label,permissions) values(?,?,?)",
                r.code(),
                r.label().strip(),
                Permissions.validate(r.permissions()));
        db.audit(actor, "创建角色", r.label());
    }

    /** 校验保留角色、在用模板与未完成任务。任一检查失败都会回滚角色变更。 */
    @Transactional
    public void editRole(String code, Actor actor, RoleRequest r) {
        lockAdmin();
        Problem.allow(code.equals(r.code()) && !PROTECTED.contains(code));
        String permissions = Permissions.validate(r.permissions());
        if (!r.permissions().contains("flow.review")) {
            for (var row : db.rows("select nodes from flow_template where enabled=true")) {
                Problem.check(
                        db.decodeList(row.str("nodes"), Node.class).stream()
                                .noneMatch(n -> code.equals(n.role())),
                        "该角色仍在已启用的审批模板中");
            }
        }
        db.change(
                "update app_role set label=?,permissions=?,rev=rev+1 where code=? and rev=?",
                r.label().strip(),
                permissions,
                code,
                r.rev());
        ensureTasksReachable();
        db.audit(actor, "更新角色权限", r.label());
    }

    /** 逐一检查当前及后续审批节点。禁止自审时，还需要至少一名发起人以外的在岗审批人。 */
    private void ensureTasksReachable() {
        for (Row task :
                db.rows(
                        "select initiator_id,step_no,nodes from flow_instance where"
                                + " state='PENDING'")) {
            var nodes = db.decodeList(task.str("nodes"), Node.class);
            // 节点号从 1 开始，数组下标从 0 开始。已经通过的节点无需再寻找审批人。
            for (Node n : nodes.subList((int) task.num("stepNo") - 1, nodes.size())) {
                var role = db.one("select permissions from app_role where code=?", n.role());
                boolean valid =
                        Arrays.asList(role.str("permissions").split(",")).contains("flow.review")
                                && db.count(
                                                "select count(*) from app_user where role_code=?"
                                                        + " and active=true and (?=true or id<>?)",
                                                n.role(),
                                                n.allowSelf(),
                                                task.num("initiatorId"))
                                        > 0;
                Problem.check(valid, "存在依赖此审批人的未完成任务，请先配置其他审批人");
            }
        }
    }

    /** 按登录名或显示名分页查询账号。结果只含管理所需字段，不返回密码摘要。 */
    public Store.Page users(String q, int page, int size) {
        String term = Store.search(q);
        return db.page(
                """
select u.id,u.username,u.display_name,u.active,u.role_code,r.label as role_label,u.member_id,
    u.auth_version as rev,u.created_at,m.name as member_name,m.card_no
from app_user u join app_role r on u.role_code=r.code left join member m on m.id=u.member_id
where lower(u.username) like ? escape '!' or lower(u.display_name) like ? escape '!'
""",
                "u.id",
                page,
                size,
                term,
                term);
    }

    /** 规范化登录名后创建账号，仅保存经过 BCrypt 处理的密码，返回新账号编号。 */
    @Transactional
    public Map<String, Long> addUser(Actor actor, AccountRequest input) {
        lockAdmin();
        validate(input);
        AuthService.passwordPolicy(input.password());
        long id =
                db.insert(
                        """
insert into app_user(username,display_name,role_code,member_id,password_hash,active,created_at)
values(?,?,?,?,?,?,?)
""",
                        input.username().toLowerCase(Locale.ROOT),
                        input.displayName().strip(),
                        input.roleCode(),
                        input.memberId(),
                        encoder.encode(input.password()),
                        input.active(),
                        db.now());
        db.audit(actor, "新建账号", input.username());
        return Map.of("id", id);
    }

    /** 修改账号或重置密码后递增凭据版本，旧会话在下次请求时失效。密码留空表示保留原密码。 */
    @Transactional
    public void editUser(long id, Actor actor, AccountRequest input) {
        lockAdmin();
        Problem.check(id != actor.id(), "不能在此修改自己的账号，请通过个人菜单修改密码");
        validate(input);
        String reset = null;
        if (input.password() != null && !input.password().isEmpty()) {
            AuthService.passwordPolicy(input.password());
            reset = encoder.encode(input.password());
        }
        db.change(
                """
update app_user set display_name=?,role_code=?,member_id=?,active=?,password_hash=coalesce(?,password_hash),
    auth_version=auth_version+1 where id=? and auth_version=? and username=?
""",
                input.displayName().strip(),
                input.roleCode(),
                input.memberId(),
                input.active(),
                reset,
                id,
                input.rev(),
                input.username());
        ensureTasksReachable();
        db.audit(actor, reset == null ? "更新账号" : "更新账号并重置密码", input.username());
    }

    /** 按操作人、动作或对象检索审计日志，供管理员回溯关键操作。 */
    public Store.Page audit(String q, int page, int size) {
        String term = Store.search(q);
        return db.page(
                """
select * from audit_log where lower(operation) like ? escape '!' or lower(actor_name) like ? escape '!'
or lower(target) like ? escape '!'
""",
                "id desc",
                page,
                size,
                term,
                term,
                term);
    }

    /** 读者身份与有效借阅证必须成对出现，防止普通账号意外绑定他人档案。 */
    private void validate(AccountRequest input) {
        Problem.check(
                ("READER".equals(input.roleCode())) == (input.memberId() != null), "仅读者账号需要绑定借阅证");
        if (input.memberId() != null)
            Problem.check(
                    db.one("select active from member where id=?", input.memberId()).flag("active"),
                    "该借阅证已停用");
        db.one("select code from app_role where code=?", input.roleCode());
    }
}
