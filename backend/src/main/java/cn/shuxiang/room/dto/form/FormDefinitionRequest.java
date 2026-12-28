package cn.shuxiang.room.dto.form;

import cn.shuxiang.room.service.FormSchema.Field;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * fields 定义控件及校验规则，flowId 为空时直接收集。published 决定是否接受填报。
 *
 * @param name 表单标题
 * @param description 填表说明
 * @param fields 控件列表，包含字段名称、类型和是否必填等规则
 * @param flowId 需要审批时关联流程模板，留空则提交后直接留档
 * @param published 是否开放填报
 * @param rev 编辑时使用的原版本号
 */
public record FormDefinitionRequest(
        @NotBlank @Size(max = 60) String name,
        @Size(max = 400) String description,
        List<Field> fields,
        Long flowId,
        boolean published,
        Integer rev) {}
