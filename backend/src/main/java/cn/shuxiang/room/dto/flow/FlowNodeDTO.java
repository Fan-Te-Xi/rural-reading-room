package cn.shuxiang.room.dto.flow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 定义审批流程中的一个步骤。
 *
 * @param name 流程设计页中显示的步骤名称，例如馆员初审
 * @param role 决定该任务分配给哪个角色
 * @param allowSelf 为 false 时，即使申请人具有对应权限也不能审批自己的申请
 */
public record FlowNodeDTO(
        // 审批步骤名称。
        @NotBlank @Size(max = 40) String name,

        // 负责这一步审批的角色代码。
        @NotBlank @Size(max = 32) String role,

        // 是否允许申请人审批自己的申请。
        boolean allowSelf) {}
