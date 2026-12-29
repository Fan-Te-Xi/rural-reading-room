package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.admin.RoleRequest;
import cn.shuxiang.room.dto.admin.SettingsRequest;
import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.AdminMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.security.PasswordPolicy;
import cn.shuxiang.room.security.Permissions;
import cn.shuxiang.room.service.AdminService;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 书屋设置、角色授权和账号维护。由 AdminController 传入已校验的参数。 */
@Service
public class AdminServiceImpl implements AdminService {
    /** 本模块的数据访问入口。 */
    private final AdminMapper mapper;

    /** 读取书屋设置、解析审批步骤并记录操作日志。 */
    private final RoomSupport db;

    /** 将新建或重置的账号密码转换为 BCrypt 摘要。 */
    private final PasswordEncoder encoder;

    /** 禁止直接修改权限的内置角色代码。 */
    private static final Set<String> PROTECTED = Set.of("ADMIN", "READER");

    public AdminServiceImpl(AdminMapper mapper, RoomSupport db, PasswordEncoder encoder) {

        this.mapper = mapper;
        this.db = db;
        this.encoder = encoder;
    }

    /** 读取唯一的书屋设置。前端用它预览应还日，借出时后端会再读一次。 */
    @Override
    public RoomSettings settings() {
        return db.settings();
    }

    /** 按版本号更新借阅规则。规则只参与后续操作，已有借阅单的应还日期保留。 */
    @Transactional
    @Override
    public RoomSettings updateSettings(Actor actor, SettingsRequest input) {
        RoomSettings settings = new RoomSettings();
        settings.setRoomName(input.roomName().strip());
        settings.setLoanDays(input.loanDays());
        settings.setLoanLimit(input.loanLimit());
        settings.setRenewLimit(input.renewLimit());
        settings.setBlockOverdue(input.blockOverdue());
        settings.setRev(input.rev());
        Problem.changed(mapper.saveRules(settings));
        db.audit(actor, "更新书屋规则", input.roomName());
        return db.settings();
    }

    /** 返回角色、可分配权限及其依赖关系，供前端绘制角色编辑表单。 */
    @Override
    public Map<String, Object> roles() {
        var roles =
                this.mapper.listForAdmin().stream()
                        .map(
                                r ->
                                        Map.of(
                                                "code",
                                                r.getCode(),
                                                "label",
                                                r.getLabel(),
                                                "permissions",
                                                r.getPermissions().split(","),
                                                "builtIn",
                                                r.getBuiltIn(),
                                                "rev",
                                                r.getRev()))
                        .toList();
        return Map.of("roles", roles, "catalog", Permissions.ALL, "requires", Permissions.REQUIRES);
    }

    /** 用管理员角色记录作为公共锁，避免两个管理员同时撤销同一审批角色的最后两个账号。 */
    private void lockAdmin() {
        Problem.require(mapper.lockAdmin());
    }

    /** 校验权限代码和依赖项后新增自定义角色，同时记录操作者。 */
    @Transactional
    @Override
    public void addRole(Actor actor, RoleRequest r) {
        lockAdmin();
        AppRole role = new AppRole();
        role.setCode(r.code());
        role.setLabel(r.label().strip());
        role.setPermissions(Permissions.validate(r.permissions()));
        Problem.changed(mapper.insertAppRole(role));
        db.audit(actor, "创建角色", r.label());
    }

    /** 校验保留角色、在用模板与未完成任务。任一检查失败都会回滚角色变更。 */
    @Transactional
    @Override
    public void editRole(String code, Actor actor, RoleRequest r) {
        lockAdmin();
        Problem.allow(code.equals(r.code()) && !PROTECTED.contains(code));
        String permissions = Permissions.validate(r.permissions());
        if (!r.permissions().contains("flow.review")) {
            for (var row : mapper.enabledTemplates()) {
                Problem.check(
                        db.decodeList(row.getNodes(), FlowNodeDTO.class).stream()
                                .noneMatch(n -> code.equals(n.role())),
                        "该角色仍在已启用的审批模板中");
            }
        }
        Problem.changed(mapper.updateRole(r, permissions, code));
        ensureTasksReachable();
        db.audit(actor, "更新角色权限", r.label());
    }

    /** 逐一检查当前及后续审批节点。禁止自审时，还需要至少一名发起人以外的在岗审批人。 */
    private void ensureTasksReachable() {
        for (FlowInstance task : mapper.pendingSteps()) {
            var nodes = db.decodeList(task.getNodes(), FlowNodeDTO.class);
            // 节点号从 1 开始，数组下标从 0 开始。已经通过的节点无需再寻找审批人。
            for (FlowNodeDTO n : nodes.subList(task.getStepNo() - 1, nodes.size())) {
                var role = Problem.require(mapper.findAppRole(n.role()));
                boolean valid =
                        Arrays.asList(role.getPermissions().split(",")).contains("flow.review")
                                && mapper.reviewers(n.role(), n.allowSelf(), task.getInitiatorId())
                                        > 0;
                Problem.check(valid, "存在依赖此审批人的未完成任务，请先配置其他审批人");
            }
        }
    }

    /** 按登录名或显示名分页查询账号。结果只含管理所需字段，不返回密码摘要。 */
    @Override
    public PageResult users(String q, int page, int size) {
        String term = RoomSupport.search(q);
        return PageResult.from(mapper.searchUsers(PageResult.request(page, size), term));
    }

    /** 规范化登录名后创建账号，仅保存经过 BCrypt 处理的密码，返回新账号编号。 */
    @Transactional
    @Override
    public Map<String, Long> addUser(Actor actor, AccountRequest input) {
        lockAdmin();
        validate(input);
        PasswordPolicy.validate(input.password());
        AppUser user = new AppUser();
        user.setUsername(input.username().toLowerCase(Locale.ROOT));
        user.setDisplayName(input.displayName().strip());
        user.setRoleCode(input.roleCode());
        user.setMemberId(input.memberId());
        user.setPasswordHash(encoder.encode(input.password()));
        user.setActive(input.active());
        user.setCreatedAt(db.now());
        Problem.changed(mapper.insertAppUser(user));
        long id = user.getId();
        db.audit(actor, "新建账号", input.username());
        return Map.of("id", id);
    }

    /** 修改账号或重置密码后递增凭据版本，旧会话在下次请求时失效。密码留空表示保留原密码。 */
    @Transactional
    @Override
    public void editUser(long id, Actor actor, AccountRequest input) {
        lockAdmin();
        Problem.check(id != actor.id(), "不能在此修改自己的账号，请通过个人菜单修改密码");
        validate(input);
        String reset = null;
        if (input.password() != null && !input.password().isEmpty()) {
            PasswordPolicy.validate(input.password());
            reset = encoder.encode(input.password());
        }
        Problem.changed(mapper.updateUser(input, reset, id));
        ensureTasksReachable();
        db.audit(actor, reset == null ? "更新账号" : "更新账号并重置密码", input.username());
    }

    /** 按操作人、动作或对象检索审计日志，供管理员回溯关键操作。 */
    @Override
    public PageResult audit(String q, int page, int size) {
        String term = RoomSupport.search(q);
        return PageResult.from(mapper.logs(PageResult.request(page, size), term));
    }

    /** 读者身份与有效借阅证必须成对出现，防止普通账号意外绑定他人档案。 */
    private void validate(AccountRequest input) {
        Problem.check(
                ("READER".equals(input.roleCode())) == (input.memberId() != null), "仅读者账号需要绑定借阅证");
        if (input.memberId() != null)
            Problem.check(
                    Problem.require(mapper.findMember(input.memberId())).getActive(), "该借阅证已停用");
        Problem.require(mapper.findAppRole(input.roleCode()));
    }
}
