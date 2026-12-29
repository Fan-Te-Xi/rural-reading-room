package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.admin.RoleRequest;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.mapper.table.AppRoleTableMapper;
import cn.shuxiang.room.mapper.table.AppUserTableMapper;
import cn.shuxiang.room.mapper.table.AuditLogTableMapper;
import cn.shuxiang.room.mapper.table.FlowInstanceTableMapper;
import cn.shuxiang.room.mapper.table.FlowTemplateTableMapper;
import cn.shuxiang.room.mapper.table.MemberTableMapper;
import cn.shuxiang.room.mapper.table.RoomSettingsTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** AdminService 对应的数据访问入口。 */
@Repository
public class AdminMapper {
    /** 维护用户账号并统计可办理审批的账号数量。 */
    private final AppUserTableMapper appUserTable;

    /** 查询角色并保存角色名称和权限。 */
    private final AppRoleTableMapper appRoleTable;

    /** 核对账号绑定的借阅证是否有效。 */
    private final MemberTableMapper memberTable;

    /** 保存书屋名称和借阅规则。 */
    private final RoomSettingsTableMapper roomSettingsTable;

    /** 查询启用的审批模板，检查角色是否还在使用。 */
    private final FlowTemplateTableMapper flowTemplateTable;

    /** 查询待处理的审批申请，防止修改权限后无人审批。 */
    private final FlowInstanceTableMapper flowInstanceTable;

    /** 分页查询操作日志。 */
    private final AuditLogTableMapper auditLogTable;

    public AdminMapper(
            AppUserTableMapper appUserTable,
            AppRoleTableMapper appRoleTable,
            MemberTableMapper memberTable,
            RoomSettingsTableMapper roomSettingsTable,
            FlowTemplateTableMapper flowTemplateTable,
            FlowInstanceTableMapper flowInstanceTable,
            AuditLogTableMapper auditLogTable) {
        this.appUserTable = appUserTable;
        this.appRoleTable = appRoleTable;
        this.memberTable = memberTable;
        this.roomSettingsTable = roomSettingsTable;
        this.flowTemplateTable = flowTemplateTable;
        this.flowInstanceTable = flowInstanceTable;
        this.auditLogTable = auditLogTable;
    }

    /** 只有页面版本与数据库一致时才保存新规则。 */
    public int saveRules(RoomSettings settings) {
        return roomSettingsTable.saveRules(settings);
    }

    /** 先显示系统内置角色，再按角色代码排序。 */
    public List<AppRole> listForAdmin() {
        return appRoleTable.listForAdmin();
    }

    /** 编辑角色或账号前锁定管理员角色，避免并发修改导致审批无人办理。 */
    public AppRole lockAdmin() {
        return appRoleTable.lockAdmin();
    }

    /** 新增角色。 */
    public int insertAppRole(AppRole item) {
        return appRoleTable.insert(item);
    }

    /** 读取启用中的审批模板。 */
    public List<FlowTemplate> enabledTemplates() {
        return flowTemplateTable.selectList(
                Wrappers.<FlowTemplate>lambdaQuery()
                        .select(FlowTemplate::getNodes)
                        .eq(FlowTemplate::getEnabled, true));
    }

    /** 保存角色权限并核对版本。 */
    public int updateRole(RoleRequest r, String permissions, String code) {
        return appRoleTable.update(
                Wrappers.<AppRole>lambdaUpdate()
                        .set(AppRole::getLabel, r.label().strip())
                        .set(AppRole::getPermissions, permissions)
                        .setIncrBy(AppRole::getRev, 1)
                        .eq(AppRole::getCode, code)
                        .eq(AppRole::getRev, r.rev()));
    }

    /** 读取待审批的步骤。 */
    public List<FlowInstance> pendingSteps() {
        return flowInstanceTable.selectList(
                Wrappers.<FlowInstance>lambdaQuery()
                        .select(
                                FlowInstance::getInitiatorId,
                                FlowInstance::getStepNo,
                                FlowInstance::getNodes)
                        .eq(FlowInstance::getState, "PENDING"));
    }

    /** 按角色代码查找角色。 */
    public AppRole findAppRole(String code) {
        return appRoleTable.selectById(code);
    }

    /** 统计有资格审批的账号，禁止自审时排除申请人。 */
    public long reviewers(String role, boolean allowSelf, long actorId) {
        return appUserTable.reviewers(role, allowSelf, actorId);
    }

    /** 用登录名或显示名称分页查找账号，查询结果不含密码摘要。 */
    public Page<Row> searchUsers(Page<Row> page, String term) {
        return appUserTable.searchUsers(page, term);
    }

    /** 新增用户账号。 */
    public int insertAppUser(AppUser item) {
        return appUserTable.insert(item);
    }

    /** 更新账号并使原登录失效。 */
    public int updateUser(AccountRequest input, String reset, long id) {
        return appUserTable.update(
                Wrappers.<AppUser>lambdaUpdate()
                        .set(AppUser::getDisplayName, input.displayName().strip())
                        .set(AppUser::getRoleCode, input.roleCode())
                        .set(AppUser::getMemberId, input.memberId())
                        .set(AppUser::getActive, input.active())
                        .set(reset != null, AppUser::getPasswordHash, reset)
                        .setIncrBy(AppUser::getAuthVersion, 1)
                        .eq(AppUser::getId, id)
                        .eq(AppUser::getAuthVersion, input.rev())
                        .eq(AppUser::getUsername, input.username()));
    }

    /** 按操作名称、操作人或目标搜索日志，最新的排在前面。 */
    public Page<Row> logs(Page<Row> page, String term) {
        return auditLogTable.logs(page, term);
    }

    /** 按读者编号查找档案。 */
    public Member findMember(long id) {
        return memberTable.selectById(id);
    }
}
