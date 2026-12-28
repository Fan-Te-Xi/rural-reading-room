package cn.shuxiang.room.dto.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 设计或发布在线表单时提交的配置。
 *
 * @param name 表单标题
 * @param description 填表说明
 * @param fields 控件列表，包含字段名称、类型和是否必填等规则
 * @param flowId 需要审批时关联流程模板，留空则提交后直接留档
 * @param published 是否开放填报
 * @param rev 编辑时使用的原版本号
 */
public record FormDefinitionRequest(
        // 表单名称。
        @NotBlank @Size(max = 60) String name,

        // 填表说明。
        @Size(max = 400) String description,

        // 表单中的字段及填写规则。
        List<FormFieldDTO> fields,

        // 审批模板编号，留空表示无需审批。
        Long flowId,

        // 表单是否发布。
        boolean published,

        // 表单版本号。
        Integer rev) {}
