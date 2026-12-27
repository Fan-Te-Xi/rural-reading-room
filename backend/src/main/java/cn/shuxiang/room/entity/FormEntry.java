package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 在线表单填报记录。对应 qinghe_library.form_entry 表的一行。
 *
 * @param id 填报编号，主键
 * @param formId 表单编号，关联 form_def
 * @param formName 提交时的表单名称
 * @param formRev 提交时的表单版本
 * @param fieldsJson 提交时的字段快照 JSON
 * @param answersJson 填报答案 JSON
 * @param state 已提交、审批中、已通过、已驳回或已撤回
 * @param creatorId 填报账号编号，关联 app_user
 * @param createdAt 提交时间
 */
public record FormEntry(
        Long id,
        Long formId,
        String formName,
        Integer formRev,
        String fieldsJson,
        String answersJson,
        String state,
        Long creatorId,
        LocalDateTime createdAt) {}
