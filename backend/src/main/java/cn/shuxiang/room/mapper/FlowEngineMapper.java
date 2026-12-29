package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.FlowHistory;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.FormEntry;
import cn.shuxiang.room.entity.ReadingEvent;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Repository;

import java.time.*;

/** FlowEngineService 对应的数据访问入口。 */
@Repository
public class FlowEngineMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public FlowEngineMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 按角色代码查找角色。 */
    public AppRole findAppRole(String code) {
        return sql.selectById(AppRole.class, code);
    }

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    public FlowTemplate lockTemplate(long id) {
        return sql.selectOne(
                FlowTemplate.class,
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(FlowTemplate::getId, id)
                        .last("FOR UPDATE"));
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

    /** 新增审批申请。 */
    public int insertFlowInstance(FlowInstance item) {
        return sql.insert(item);
    }

    /** 新增审批历史。 */
    public int insertFlowHistory(FlowHistory item) {
        return sql.insert(item);
    }

    /** 处理前锁定申请，防止两个人同时办理同一个步骤。 */
    public FlowInstance lockInstance(long id) {
        return sql.selectOne(
                FlowInstance.class,
                Wrappers.<FlowInstance>lambdaQuery()
                        .eq(FlowInstance::getId, id)
                        .last("FOR UPDATE"));
    }

    /** 将申请交给下一审批节点。 */
    public int advance(int step, FlowNodeDTO next, long id) {
        return sql.update(
                FlowInstance.class,
                Wrappers.<FlowInstance>lambdaUpdate()
                        .set(FlowInstance::getStepNo, step + 1)
                        .set(FlowInstance::getAssignedRole, next.role())
                        .set(FlowInstance::getAllowSelf, next.allowSelf())
                        .eq(FlowInstance::getId, id));
    }

    /** 保存审批结果和结束时间。 */
    public int finish(String state, LocalDateTime now, long id) {
        return sql.update(
                FlowInstance.class,
                Wrappers.<FlowInstance>lambdaUpdate()
                        .set(FlowInstance::getState, state)
                        .set(FlowInstance::getFinishedAt, now)
                        .set(FlowInstance::getAssignedRole, null)
                        .eq(FlowInstance::getId, id));
    }

    /** 先锁活动，再检查剩余名额。 */
    public ReadingEvent lock(long id) {
        return sql.selectOne(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaQuery()
                        .eq(ReadingEvent::getId, id)
                        .last("FOR UPDATE"));
    }

    /** 更新活动发布状态。 */
    public int completeEvent(String target, long objectId) {
        return sql.update(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, target)
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, objectId)
                        .eq(ReadingEvent::getState, "PENDING"));
    }

    /** 仅审批中的记录允许回写审批结果。 */
    public int complete(long id, String state) {
        return sql.update(
                FormEntry.class,
                Wrappers.<FormEntry>lambdaUpdate()
                        .set(FormEntry::getState, state)
                        .eq(FormEntry::getId, id)
                        .eq(FormEntry::getState, "PENDING"));
    }
}
