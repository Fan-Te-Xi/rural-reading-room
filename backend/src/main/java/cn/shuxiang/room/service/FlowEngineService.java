package cn.shuxiang.room.service;

import cn.shuxiang.room.dto.flow.FlowNodeDTO;
import cn.shuxiang.room.security.Actor;

import java.util.List;

/** 活动发布和在线表单共用的审批服务，负责发起申请和推进审批。 */
public interface FlowEngineService {

    /** 校验审批节点数量及各角色的审批权限。 */
    List<FlowNodeDTO> validate(List<FlowNodeDTO> nodes);

    /** 按模板创建审批实例，保存申请内容并返回流程编号。 */
    long start(
            Actor actor,
            long templateId,
            String purpose,
            long objectId,
            String title,
            Object payload);

    /** 判断当前用户能否审批这个步骤。 */
    boolean canReview(
            Actor actor, String assignedRole, long initiatorId, String state, FlowNodeDTO node);

    /** 核对当前节点后处理同意、驳回或撤回操作。 */
    void decide(Actor actor, long id, int expectedStep, String action, String comment);
}
