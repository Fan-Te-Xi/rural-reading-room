package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 操作日志。对应 qinghe_library.audit_log 表的一行。
 *
 * @param id 日志编号，主键
 * @param actorId 操作账号编号，关联 app_user
 * @param actorName 操作人姓名快照
 * @param operation 业务动作
 * @param target 操作对象摘要
 * @param createdAt 记录时间
 */
public record AuditLog(
        Long id,
        Long actorId,
        String actorName,
        String operation,
        String target,
        LocalDateTime createdAt) {}
