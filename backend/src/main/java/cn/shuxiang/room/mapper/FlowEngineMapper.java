package cn.shuxiang.room.mapper;

import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.FlowHistory;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.mapper.table.AppRoleTableMapper;
import cn.shuxiang.room.mapper.table.AppUserTableMapper;
import cn.shuxiang.room.mapper.table.FlowHistoryTableMapper;
import cn.shuxiang.room.mapper.table.FlowInstanceTableMapper;
import cn.shuxiang.room.mapper.table.FlowTemplateTableMapper;
import cn.shuxiang.room.mapper.table.FormEntryTableMapper;
import cn.shuxiang.room.mapper.table.ReadingEventTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Repository;

import java.time.*;

/** FlowEngineService 对应的数据访问入口。 */
@Repository
public class FlowEngineMapper {
    /** 统计当前步骤有资格审批的用户数量。 */
    private final AppUserTableMapper appUserTable;

    /** 核对每个审批角色是否拥有审批权限。 */
    private final AppRoleTableMapper appRoleTable;

    /** 读取并锁定本次申请使用的审批模板。 */
    private final FlowTemplateTableMapper flowTemplateTable;

    /** 记录申请发起和每一步审批的处理结果。 */
    private final FlowHistoryTableMapper flowHistoryTable;

    /** 审批结束时核对活动时间并更新活动状态。 */
    private final ReadingEventTableMapper readingEventTable;

    /** 审批结束时更新表单填报记录的状态。 */
    private final FormEntryTableMapper formEntryTable;

    /** 保存审批申请并更新当前步骤和审批结果。 */
    private final FlowInstanceTableMapper flowInstanceTable;

    public FlowEngineMapper(
            AppUserTableMapper appUserTable,
            AppRoleTableMapper appRoleTable,
            FlowTemplateTableMapper flowTemplateTable,
            FlowHistoryTableMapper flowHistoryTable,
            ReadingEventTableMapper readingEventTable,
            FormEntryTableMapper formEntryTable,
            FlowInstanceTableMapper flowInstanceTable) {
        this.appUserTable = appUserTable;
        this.appRoleTable = appRoleTable;
        this.flowTemplateTable = flowTemplateTable;
        this.flowHistoryTable = flowHistoryTable;
        this.readingEventTable = readingEventTable;
        this.formEntryTable = formEntryTable;
        this.flowInstanceTable = flowInstanceTable;
    }

    /** 按角色代码查找角色。 */
    public AppRole findAppRole(String code) {
        return appRoleTable.selectById(code);
    }

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    public FlowTemplate lockTemplate(long id) {
        return flowTemplateTable.lockTemplate(id);
    }

    /** 统计有资格审批的账号，禁止自审时排除申请人。 */
    public long reviewers(String role, boolean allowSelf, long actorId) {
        return appUserTable.reviewers(role, allowSelf, actorId);
    }

    /** 新增审批申请。 */
    public int insertFlowInstance(FlowInstance item) {
        return flowInstanceTable.insert(item);
    }

    /** 新增审批历史。 */
    public int insertFlowHistory(FlowHistory item) {
        return flowHistoryTable.insert(item);
    }

    /** 处理前锁定申请，防止两个人同时办理同一个步骤。 */
    public FlowInstance lockInstance(long id) {
        return flowInstanceTable.lockInstance(id);
    }

    /** 将申请交给下一审批节点。 */
    public int advance(int step, FlowNodeDTO next, long id) {
        return flowInstanceTable.update(
                Wrappers.<FlowInstance>lambdaUpdate()
                        .set(FlowInstance::getStepNo, step + 1)
                        .set(FlowInstance::getAssignedRole, next.role())
                        .set(FlowInstance::getAllowSelf, next.allowSelf())
                        .eq(FlowInstance::getId, id));
    }

    /** 保存审批结果和结束时间。 */
    public int finish(String state, LocalDateTime now, long id) {
        return flowInstanceTable.update(
                Wrappers.<FlowInstance>lambdaUpdate()
                        .set(FlowInstance::getState, state)
                        .set(FlowInstance::getFinishedAt, now)
                        .set(FlowInstance::getAssignedRole, null)
                        .eq(FlowInstance::getId, id));
    }

    /** 先锁活动，再检查剩余名额。 */
    public ReadingEvent lock(long id) {
        return readingEventTable.lock(id);
    }

    /** 更新活动发布状态。 */
    public int completeEvent(String target, long objectId) {
        return readingEventTable.update(
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, target)
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, objectId)
                        .eq(ReadingEvent::getState, "PENDING"));
    }

    /** 仅审批中的记录允许回写审批结果。 */
    public int complete(long id, String state) {
        return formEntryTable.complete(id, state);
    }
}
