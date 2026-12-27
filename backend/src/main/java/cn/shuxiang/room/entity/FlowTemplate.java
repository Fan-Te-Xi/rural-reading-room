package cn.shuxiang.room.entity;


/**
 * 审批流程模板。对应 qinghe_library.flow_template 表的一行。
 *
 * @param id 模板编号，主键
 * @param name 模板名称
 * @param purpose 用途，EVENT 活动或 FORM 表单
 * @param nodes 顺序审批节点配置 JSON
 * @param enabled 模板是否启用
 * @param rev 模板版本号
 */
public record FlowTemplate(
        Long id, String name, String purpose, String nodes, Boolean enabled, Integer rev) {}
