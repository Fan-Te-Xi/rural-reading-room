package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.entity.FlowHistory;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FormEntry;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.AppRoleMapper;
import cn.shuxiang.room.mapper.AuthMapper;
import cn.shuxiang.room.mapper.FlowEngineMapper;
import cn.shuxiang.room.mapper.FlowHistoryMapper;
import cn.shuxiang.room.mapper.FlowMapper;
import cn.shuxiang.room.mapper.FormEntryMapper;
import cn.shuxiang.room.mapper.ReadingEventMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FlowEngineService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** 活动与表单共用的顺序审批引擎。每次发起都复制节点与业务内容，后来修改模板不会改变在办任务。 */
@Service
public class FlowEngineServiceImpl implements FlowEngineService {
    /** 统计当前步骤有资格审批的用户数量。 */
    private final AuthMapper users;

    /** 核对每个审批角色是否拥有审批权限。 */
    private final AppRoleMapper roles;

    /** 读取并锁定本次申请使用的审批模板。 */
    private final FlowMapper templates;

    /** 记录申请发起和每一步审批的处理结果。 */
    private final FlowHistoryMapper historyMapper;

    /** 审批结束时核对活动时间并更新活动状态。 */
    private final ReadingEventMapper events;

    /** 审批结束时更新表单填报记录的状态。 */
    private final FormEntryMapper entries;

    /** 处理审批内容的 JSON 转换、办理时间和操作日志。 */
    private final RoomSupport db;

    /** 保存审批申请并更新当前步骤和审批结果。 */
    private final FlowEngineMapper mapper;

    public FlowEngineServiceImpl(
            AuthMapper users,
            AppRoleMapper roles,
            FlowMapper templates,
            FlowHistoryMapper historyMapper,
            ReadingEventMapper events,
            FormEntryMapper entries,
            FlowEngineMapper mapper,
            RoomSupport db) {
        this.users = users;
        this.roles = roles;
        this.templates = templates;
        this.historyMapper = historyMapper;
        this.events = events;
        this.entries = entries;

        this.mapper = mapper;
        this.db = db;
    }

    /** 每个模板含 1 至 10 个节点。逐一查库确认角色存在且具有 flow.review 权限。 */
    @Override
    public List<FlowNodeDTO> validate(List<FlowNodeDTO> nodes) {
        Problem.check(nodes != null && !nodes.isEmpty() && nodes.size() <= 10, "请设置 1 至 10 个审批节点");
        for (FlowNodeDTO n : nodes) {
            var role = roles.selectById(n.role());
            Problem.check(
                    role != null
                            && Arrays.asList(role.getPermissions().split(","))
                                    .contains("flow.review"),
                    "节点“" + n.name() + "”的角色没有审批权限");
        }
        return nodes;
    }

    /**
     * 锁定模板并检查各节点能否找到审批人，保存快照并分派第一步。
     *
     * @param actor 申请人，用于判断禁止自审的节点还有没有其他审核人
     * @param templateId 流程模板主键
     * @param purpose EVENT 表示活动发布，FORM 表示在线表单
     * @param objectId 活动编号或填报记录编号，由 purpose 确定所属的表
     * @param title 待办列表中显示的标题
     * @param payload 申请时的业务内容，供审批人复核
     * @return 新建的流程实例编号
     */
    @Override
    @Transactional
    public long start(
            Actor actor,
            long templateId,
            String purpose,
            long objectId,
            String title,
            Object payload) {
        // 送审时读取并保存当前模板。以后管理员调整审批顺序，已经送审的申请仍沿用旧顺序。
        var template = Problem.require(templates.lockTemplate(templateId));
        Problem.check(
                template.getEnabled() && purpose.equals(template.getPurpose()), "流程不可用或与业务不匹配");
        var nodes = validate(db.decodeList(template.getNodes(), FlowNodeDTO.class));
        for (FlowNodeDTO n : nodes) {
            long eligible = users.reviewers(n.role(), n.allowSelf(), actor.id());
            Problem.check(eligible > 0, "“" + n.name() + "”没有可审批的账号，请联系管理员配置");
        }
        FlowInstance instance = new FlowInstance();
        instance.setTemplateId(templateId);
        instance.setTemplateRev(template.getRev());
        instance.setFlowName(template.getName());
        instance.setTitle(title);
        instance.setPurpose(purpose);
        instance.setObjectId(objectId);
        instance.setNodes(template.getNodes());
        instance.setStepNo(1);
        instance.setAssignedRole(nodes.get(0).role());
        instance.setState("PENDING");
        instance.setInitiatorId(actor.id());
        instance.setCreatedAt(db.now());
        instance.setPayload(db.encode(payload));
        instance.setAllowSelf(nodes.get(0).allowSelf());
        Problem.changed(mapper.insert(instance));
        long id = instance.getId();
        history(id, 0, "发起申请", "START", actor.id(), "");
        db.audit(actor, "发起审批", title);
        return id;
    }

    /** 向 flow_history 追加一条操作。第 0 步表示发起申请，实际审批从第 1 步开始。 */
    private void history(
            long id, int step, String node, String action, long userId, String comment) {
        FlowHistory history = new FlowHistory();
        history.setInstanceId(id);
        history.setStepNo(step);
        history.setNodeName(node);
        history.setAction(action);
        history.setActorId(userId);
        history.setCommentText(comment);
        history.setCreatedAt(db.now());
        Problem.changed(historyMapper.insert(history));
    }

    /** 审核人必须同时满足权限、当前分派角色、自审规则和待办状态四项条件。 */
    @Override
    public boolean canReview(
            Actor actor, String assignedRole, long initiatorId, String state, FlowNodeDTO node) {
        return actor.can("flow.review")
                && actor.roleCode().equals(assignedRole)
                && (node.allowSelf() || actor.id() != initiatorId)
                && "PENDING".equals(state);
    }

    /** 锁定实例后比对 expectedStep。只有中间节点同意才继续流转，其余情况办结并回写业务记录。 */
    @Override
    @Transactional
    public void decide(Actor actor, long id, int expectedStep, String action, String comment) {
        FlowInstance flow =
                Problem.require(
                        mapper.selectOne(
                                Wrappers.<FlowInstance>lambdaQuery()
                                        .eq(FlowInstance::getId, id)
                                        .last("FOR UPDATE")));
        // 先加锁再比对节点号。即使相邻节点属于同一个角色，也不能用旧页面连续审批两次。
        int step = flow.getStepNo();
        if (!flow.getState().equals("PENDING") || step != expectedStep)
            throw Problem.conflict("任务已被处理，请刷新列表");
        var nodes = db.decodeList(flow.getNodes(), FlowNodeDTO.class);
        FlowNodeDTO current = nodes.get(step - 1);
        if ("WITHDRAW".equals(action)) {
            Problem.allow(actor.id() == flow.getInitiatorId());
        } else {
            Problem.allow(
                    canReview(
                            actor,
                            flow.getAssignedRole(),
                            flow.getInitiatorId(),
                            flow.getState(),
                            current));
            Problem.check(Set.of("APPROVE", "REJECT").contains(action), "不支持的审批动作");
            Problem.check(!"REJECT".equals(action) || !comment.isBlank(), "驳回时请填写原因");
        }
        history(id, step, current.name(), action, actor.id(), comment);
        // 节点编号从 1 开始，数组下标从 0 开始。当前编号 step 刚好是下一个节点的数组下标。
        if ("APPROVE".equals(action) && step < nodes.size()) {
            Problem.changed(
                    mapper.update(
                            Wrappers.<FlowInstance>lambdaUpdate()
                                    .set(FlowInstance::getStepNo, step + 1)
                                    .set(FlowInstance::getAssignedRole, nodes.get(step).role())
                                    .set(FlowInstance::getAllowSelf, nodes.get(step).allowSelf())
                                    .eq(FlowInstance::getId, id)));
        } else {
            String state =
                    switch (action) {
                        case "APPROVE" -> "APPROVED";
                        case "REJECT" -> "REJECTED";
                        default -> "WITHDRAWN";
                    };
            // 业务回写与流程办结共用事务。若活动过期无法发布，本次审批历史也一并撤销。
            finishBusiness(flow, state);
            Problem.changed(
                    mapper.update(
                            Wrappers.<FlowInstance>lambdaUpdate()
                                    .set(FlowInstance::getState, state)
                                    .set(FlowInstance::getFinishedAt, db.now())
                                    .set(FlowInstance::getAssignedRole, null)
                                    .eq(FlowInstance::getId, id)));
        }
        db.audit(
                actor,
                switch (action) {
                    case "APPROVE" -> "同意审批";
                    case "REJECT" -> "驳回审批";
                    default -> "撤回申请";
                },
                flow.getTitle() + " / " + current.name());
    }

    /** 把审批终态映射回关联对象。例如活动同意后发布，表单同意后标为已通过，撤回活动则回到草稿。 */
    private void finishBusiness(FlowInstance flow, String state) {
        long objectId = flow.getObjectId();
        switch (flow.getPurpose()) {
            case "EVENT" -> {
                String target =
                        switch (state) {
                            case "APPROVED" -> "PUBLISHED";
                            case "WITHDRAWN" -> "DRAFT";
                            default -> "REJECTED";
                        };
                if (state.equals("APPROVED")) {
                    var event = Problem.require(events.lock(objectId));
                    Problem.check(db.now().isBefore(event.getEndsAt()), "活动时间已过，请驳回后调整场次");
                }
                Problem.changed(
                        events.update(
                                Wrappers.<ReadingEvent>lambdaUpdate()
                                        .set(ReadingEvent::getState, target)
                                        .setIncrBy(ReadingEvent::getRev, 1)
                                        .eq(ReadingEvent::getId, objectId)
                                        .eq(ReadingEvent::getState, "PENDING")));
            }
            case "FORM" ->
                    Problem.changed(
                            entries.update(
                                    Wrappers.<FormEntry>lambdaUpdate()
                                            .set(FormEntry::getState, state)
                                            .eq(FormEntry::getId, objectId)
                                            .eq(FormEntry::getState, "PENDING")));
            default -> throw new IllegalStateException("Unknown workflow purpose");
        }
    }
}
