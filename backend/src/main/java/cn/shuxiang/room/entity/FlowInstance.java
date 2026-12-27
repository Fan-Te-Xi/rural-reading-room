package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 流程实例与当前待办。对应 qinghe_library.flow_instance 表的一行。
 *
 * @param id 实例编号，主键
 * @param templateId 流程模板编号，关联 flow_template
 * @param templateRev 发起时的模板版本
 * @param flowName 流程名称快照
 * @param title 待办标题
 * @param purpose 业务类型，EVENT 活动或 FORM 表单
 * @param objectId 关联活动或填报记录的编号
 * @param nodes 审批节点快照 JSON
 * @param stepNo 当前节点序号
 * @param assignedRole 当前受理角色代码，关联 app_role
 * @param state 审批中、已通过、已驳回或已撤回
 * @param initiatorId 发起账号编号，关联 app_user
 * @param createdAt 发起时间
 * @param finishedAt 办结时间
 * @param payload 业务内容快照 JSON
 * @param allowSelf 当前节点是否允许发起人自审
 */
public record FlowInstance(
        Long id,
        Long templateId,
        Integer templateRev,
        String flowName,
        String title,
        String purpose,
        Long objectId,
        String nodes,
        Integer stepNo,
        String assignedRole,
        String state,
        Long initiatorId,
        LocalDateTime createdAt,
        LocalDateTime finishedAt,
        String payload,
        Boolean allowSelf) {}
