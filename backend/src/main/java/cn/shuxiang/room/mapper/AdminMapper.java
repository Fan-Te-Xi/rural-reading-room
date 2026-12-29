package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.admin.AccountRequest;
import cn.shuxiang.room.dto.admin.RoleRequest;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.AuditLog;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.RoomSettings;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** AdminService 对应的数据访问入口。 */
@Repository
public class AdminMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public AdminMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 只有页面版本与数据库一致时才保存新规则。 */
    public int saveRules(RoomSettings settings) {
        return sql.update(
                RoomSettings.class,
                Wrappers.<RoomSettings>lambdaUpdate()
                        .set(RoomSettings::getRoomName, settings.getRoomName())
                        .set(RoomSettings::getLoanDays, settings.getLoanDays())
                        .set(RoomSettings::getLoanLimit, settings.getLoanLimit())
                        .set(RoomSettings::getRenewLimit, settings.getRenewLimit())
                        .set(RoomSettings::getBlockOverdue, settings.getBlockOverdue())
                        .setIncrBy(RoomSettings::getRev, 1)
                        .eq(RoomSettings::getId, 1)
                        .eq(RoomSettings::getRev, settings.getRev()));
    }

    /** 先显示系统内置角色，再按角色代码排序。 */
    public List<AppRole> listForAdmin() {
        return sql.selectList(
                AppRole.class,
                Wrappers.<AppRole>lambdaQuery()
                        .orderByDesc(AppRole::getBuiltIn)
                        .orderByAsc(AppRole::getCode));
    }

    /** 编辑角色或账号前锁定管理员角色，避免并发修改导致审批无人办理。 */
    public AppRole lockAdmin() {
        return sql.selectOne(
                AppRole.class,
                Wrappers.<AppRole>lambdaQuery().eq(AppRole::getCode, "ADMIN").last("FOR UPDATE"));
    }

    /** 新增角色。 */
    public int insertAppRole(AppRole item) {
        return sql.insert(item);
    }

    /** 读取启用中的审批模板。 */
    public List<FlowTemplate> enabledTemplates() {
        return sql.selectList(
                FlowTemplate.class,
                Wrappers.<FlowTemplate>lambdaQuery()
                        .select(FlowTemplate::getNodes)
                        .eq(FlowTemplate::getEnabled, true));
    }

    /** 保存角色权限并核对版本。 */
    public int updateRole(RoleRequest r, String permissions, String code) {
        return sql.update(
                AppRole.class,
                Wrappers.<AppRole>lambdaUpdate()
                        .set(AppRole::getLabel, r.label().strip())
                        .set(AppRole::getPermissions, permissions)
                        .setIncrBy(AppRole::getRev, 1)
                        .eq(AppRole::getCode, code)
                        .eq(AppRole::getRev, r.rev()));
    }

    /** 读取待审批的步骤。 */
    public List<FlowInstance> pendingSteps() {
        return sql.selectList(
                FlowInstance.class,
                Wrappers.<FlowInstance>lambdaQuery()
                        .select(
                                FlowInstance::getInitiatorId,
                                FlowInstance::getStepNo,
                                FlowInstance::getNodes)
                        .eq(FlowInstance::getState, "PENDING"));
    }

    /** 按角色代码查找角色。 */
    public AppRole findAppRole(String code) {
        return sql.selectById(AppRole.class, code);
    }

    /** 统计有资格审批的账号，禁止自审时排除申请人。 */
    public long reviewers(String role, boolean allowSelf, long actorId) {
        return sql.selectCount(
                AppUser.class,
                Wrappers.<AppUser>lambdaQuery()
                        .eq(AppUser::getActive, true)
                        .eq(AppUser::getRoleCode, role)
                        .ne(!allowSelf, AppUser::getId, actorId));
    }

    /** 用登录名或显示名称分页查找账号，查询结果不含密码摘要。 */
    public Page<Row> searchUsers(Page<Row> page, String term) {
        var query =
                Wrappers.<AppUser>query()
                        .apply(
                                "lower(u.username) like {0} escape '!' or lower(u.display_name)"
                                        + " like {0} escape '!'",
                                term)
                        .orderByAsc("u.id");
        page.setRecords(sql.rows("AdminMapper.userPage", page, query, Map.of()));
        return page;
    }

    /** 新增用户账号。 */
    public int insertAppUser(AppUser item) {
        return sql.insert(item);
    }

    /** 更新账号并使原登录失效。 */
    public int updateUser(AccountRequest input, String reset, long id) {
        return sql.update(
                AppUser.class,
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
        var query =
                Wrappers.<AuditLog>lambdaQuery()
                        .apply(
                                "lower(operation) like {0} escape '!' or lower(actor_name) like {0}"
                                        + " escape '!' or lower(target) like {0} escape '!'",
                                term)
                        .orderByDesc(AuditLog::getId);
        page.setRecords(sql.selectRows(AuditLog.class, page, query));
        return page;
    }

    /** 按读者编号查找档案。 */
    public Member findMember(long id) {
        return sql.selectById(Member.class, id);
    }

    /** 保存一条后台操作日志。 */
    public int insertLog(AuditLog log) {
        return sql.insert(log);
    }
}
