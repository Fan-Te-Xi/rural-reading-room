package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 在线表单定义。对应 qinghe_library.form_def 表的一行。
 *
 * @param id 表单编号，主键
 * @param name 表单名称
 * @param description 表单说明
 * @param fieldsJson 字段及校验规则 JSON
 * @param flowId 关联流程模板编号，可为空，关联 flow_template
 * @param published 是否已发布
 * @param rev 表单版本号
 * @param updatedAt 最近更新时间
 */
public record FormDef(
        Long id,
        String name,
        String description,
        String fieldsJson,
        Long flowId,
        Boolean published,
        Integer rev,
        LocalDateTime updatedAt) {}
