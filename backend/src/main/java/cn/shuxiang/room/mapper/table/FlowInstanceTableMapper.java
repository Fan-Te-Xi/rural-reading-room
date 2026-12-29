package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.FlowInstance;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 保存审批申请，按当前用户权限查询流程。 */
public interface FlowInstanceTableMapper extends BaseMapper<FlowInstance> {
    /** 按发起人、办理历史或分派角色筛选申请，普通用户只能看与自己有关的任务。 */
    default Page<Row> flows(Page<Row> page, String tab, long actorId, String role, boolean admin) {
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
        page.setRecords(summaries(page, query.orderByDesc("f.id")));
        return page;
    }

    /** 先查摘要，服务层确认访问权限后才读取申请内容。 */
    default Row summary(long id) {
        return summaries(null, Wrappers.<FlowInstance>query().eq("f.id", id)).stream()
                .findFirst()
                .orElse(null);
    }

    /** 联查发起人姓名和当前审批角色名称。 */
    List<Row> summaries(Page<Row> page, @Param(Constants.WRAPPER) QueryWrapper<FlowInstance> query);

    /** 处理前锁定申请，防止两个人同时办理同一个步骤。 */
    default FlowInstance lockInstance(long id) {
        return selectOne(
                Wrappers.<FlowInstance>lambdaQuery()
                        .eq(FlowInstance::getId, id)
                        .last("FOR UPDATE"));
    }
}
