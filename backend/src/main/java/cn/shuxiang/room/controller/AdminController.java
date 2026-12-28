package cn.shuxiang.room.controller;

import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.admin.RoleRequest;
import cn.shuxiang.room.dto.admin.SettingsRequest;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.AdminService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 管理书屋规则、账号、角色与审计。修改角色会影响该角色下的账号。保存前要确认尚未办结的审批仍然有人能处理。 */
@RestController
@RequestMapping("/api")
public class AdminController {
    /** 处理账号、角色、书屋设置和操作日志的业务。 */
    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    /** 管理系统账号和角色所需的权限。 */
    private static final String MANAGE = "hasAuthority('admin.users')";

    /** 读取唯一的书屋设置。前端用它预览应还日，借出时后端会再读一次。 */
    @GetMapping("/settings")
    public Result<RoomSettings> settings() {
        return Result.success(service.settings());
    }

    /** 按版本号更新借阅规则。规则只参与后续操作，已有借阅单的应还日期保留。 */
    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('admin.settings')")
    public Result<RoomSettings> updateSettings(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody SettingsRequest input) {
        return Result.success(service.updateSettings(actor, input));
    }

    /** 返回角色、可分配权限及其依赖关系，供前端绘制角色编辑表单。 */
    @GetMapping("/admin/roles")
    @PreAuthorize(MANAGE)
    public Result<Map<String, Object>> roles() {
        return Result.success(service.roles());
    }

    /** 校验权限代码和依赖项后新增自定义角色，同时记录操作者。 */
    @PostMapping("/admin/roles")
    @PreAuthorize(MANAGE)
    public Result<Void> addRole(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody RoleRequest r) {
        service.addRole(actor, r);
        return Result.success();
    }

    /** 校验保留角色、在用模板与未完成任务。任一检查失败都会回滚角色变更。 */
    @PutMapping("/admin/roles/{code}")
    @PreAuthorize(MANAGE)
    public Result<Void> editRole(
            @PathVariable String code,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody RoleRequest r) {
        service.editRole(code, actor, r);
        return Result.success();
    }

    /** 按登录名或显示名分页查询账号。结果只含管理所需字段，不返回密码摘要。 */
    @GetMapping("/admin/users")
    @PreAuthorize(MANAGE)
    public Result<PageResult> users(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.success(service.users(q, page, size));
    }

    /** 规范化登录名后创建账号，仅保存经过 BCrypt 处理的密码，返回新账号编号。 */
    @PostMapping("/admin/users")
    @PreAuthorize(MANAGE)
    public Result<Map<String, Long>> addUser(
            @AuthenticationPrincipal Actor actor, @RequestBody @Valid AccountRequest input) {
        return Result.success(service.addUser(actor, input));
    }

    /** 修改账号或重置密码后递增凭据版本，旧会话在下次请求时失效。密码留空表示保留原密码。 */
    @PutMapping("/admin/users/{id}")
    @PreAuthorize(MANAGE)
    public Result<Void> editUser(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @RequestBody @Valid AccountRequest input) {
        service.editUser(id, actor, input);
        return Result.success();
    }

    /** 按操作人、动作或对象检索审计日志，供管理员回溯关键操作。 */
    @GetMapping("/admin/audit")
    @PreAuthorize("hasAuthority('audit.read')")
    public Result<PageResult> audit(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return Result.success(service.audit(q, page, size));
    }
}
