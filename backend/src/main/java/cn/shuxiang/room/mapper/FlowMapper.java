package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.FlowHistory;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.FormDef;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** FlowService 对应的数据访问入口。 */
@Repository
public class FlowMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public FlowMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 按权限查询流程模板。 */
    public List<FlowTemplate> templates(boolean all) {
        return sql.selectList(
                FlowTemplate.class,
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(!all, FlowTemplate::getEnabled, true)
                        .orderByAsc(FlowTemplate::getId));
    }

    /** 按角色代码查询角色。 */
    public List<AppRole> reviewRoles() {
        return sql.selectList(
                AppRole.class, Wrappers.<AppRole>lambdaQuery().orderByAsc(AppRole::getCode));
    }

    /** 新增流程模板。 */
    public int insertFlowTemplate(FlowTemplate item) {
        return sql.insert(item);
    }

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    public FlowTemplate lockTemplate(long id) {
        return sql.selectOne(
                FlowTemplate.class,
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(FlowTemplate::getId, id)
                        .last("FOR UPDATE"));
    }

    /** 检查是否有发布中的表单依赖此模板。 */
    public boolean publishedForms(long id) {
        return sql.exists(
                FormDef.class,
                Wrappers.<FormDef>lambdaQuery()
                        .eq(FormDef::getFlowId, id)
                        .eq(FormDef::getPublished, true));
    }

    /** 修改模板并检查版本。 */
    public int updateTemplate(FlowTemplateRequest t, String nodes, long id) {
        return sql.update(
                FlowTemplate.class,
                Wrappers.<FlowTemplate>lambdaUpdate()
                        .set(FlowTemplate::getName, t.name().strip())
                        .set(FlowTemplate::getNodes, nodes)
                        .set(FlowTemplate::getEnabled, t.enabled())
                        .setIncrBy(FlowTemplate::getRev, 1)
                        .eq(FlowTemplate::getId, id)
                        .eq(FlowTemplate::getRev, t.rev())
                        .eq(FlowTemplate::getPurpose, t.purpose()));
    }

    /** 按发起人、办理历史或分派角色筛选申请，普通用户只能看与自己有关的任务。 */
    public Page<Row> flows(Page<Row> page, String tab, long actorId, String role, boolean admin) {
        var query = Wrappers.<FlowInstance>query();
        switch (tab) {
            case "mine" -> query.eq("f.initiator_id", actorId);
            case "done" ->
                    query.exists(
                            "select 1 from flow_history h where h.instance_id=f.id and"
                                    + " h.actor_id={0} and h.action in ('APPROVE','REJECT')",
                            actorId);
            case "todo" ->
                    query.eq("f.state", "PENDING")
                            .eq("f.assigned_role", role)
                            .and(
                                    q ->
                                            q.ne("f.initiator_id", actorId)
                                                    .or()
                                                    .eq("f.allow_self", true));
            case "all" -> {
                if (!admin)
                    query.and(
                            q ->
                                    q.eq("f.initiator_id", actorId)
                                            .or(
                                                    r ->
                                                            r.eq("f.assigned_role", role)
                                                                    .eq("f.state", "PENDING"))
                                            .or()
                                            .exists(
                                                    "select 1 from flow_history h where"
                                                        + " h.instance_id=f.id and h.actor_id={0}",
                                                    actorId));
            }
            default -> throw new IllegalArgumentException("未知审批视图");
        }
        page.setRecords(
                sql.rows("FlowMapper.summaries", page, query.orderByDesc("f.id"), Map.of()));
        return page;
    }

    /** 先查摘要，服务层确认访问权限后才读取申请内容。 */
    public Row summary(long id) {
        return sql
                .rows(
                        "FlowMapper.summaries",
                        null,
                        Wrappers.<FlowInstance>query().eq("f.id", id),
                        Map.of())
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** 检查用户是否办理过指定申请，决定他能否查看详情。 */
    public boolean participated(long instanceId, long actorId) {
        return sql.exists(
                FlowHistory.class,
                Wrappers.<FlowHistory>lambdaQuery()
                        .eq(FlowHistory::getInstanceId, instanceId)
                        .eq(FlowHistory::getActorId, actorId));
    }

    /** 查询提交时的业务内容。 */
    public FlowInstance payload(long id) {
        return sql.selectOne(
                FlowInstance.class,
                Wrappers.<FlowInstance>lambdaQuery()
                        .select(FlowInstance::getPayload)
                        .eq(FlowInstance::getId, id));
    }

    /** 按操作先后顺序查询审批历史。 */
    public List<Row> listByInstance(long id) {
        return sql.rows(
                "FlowMapper.withActor",
                null,
                Wrappers.<FlowHistory>query().eq("h.instance_id", id).orderByAsc("h.id"),
                Map.of());
    }
}
