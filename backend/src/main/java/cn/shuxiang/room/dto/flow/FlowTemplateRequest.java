package cn.shuxiang.room.dto.flow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 创建或修改审批模板时提交的设置。
 *
 * @param name 流程模板名称
 * @param purpose EVENT 用于阅读活动，FORM 用于在线表单
 * @param nodes 按先后顺序排列的审批节点，每项指定负责的角色
 * @param enabled 停用后不再接受新申请
 * @param rev 编辑页面读取的模板版本
 */
public record FlowTemplateRequest(
        // 审批模板名称。
        @NotBlank @Size(max = 60) String name,

        // 审批用途，EVENT 表示活动发布，FORM 表示表单填报。
        @NotNull @Pattern(regexp = "EVENT|FORM") String purpose,

        // 按办理顺序排列的审批步骤。
        @NotEmpty @Size(max = 10) List<@NotNull @Valid FlowNodeDTO> nodes,

        // 审批模板是否启用。
        boolean enabled,

        // 审批模板版本号。
        Integer rev) {}
