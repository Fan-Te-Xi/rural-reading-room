package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 流程处理历史。对应 qinghe_library.flow_history 表的一行。
 *
 * @param id 历史记录编号，主键
 * @param instanceId 所属流程实例编号，关联 flow_instance
 * @param stepNo 办理节点序号
 * @param nodeName 办理节点名称
 * @param action 审批动作
 * @param actorId 办理账号编号，关联 app_user
 * @param commentText 处理意见
 * @param createdAt 操作时间
 */
public record FlowHistory(
        Long id,
        Long instanceId,
        Integer stepNo,
        String nodeName,
        String action,
        Long actorId,
        String commentText,
        LocalDateTime createdAt) {}
