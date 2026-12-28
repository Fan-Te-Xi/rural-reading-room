package cn.shuxiang.room.dto.flow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 记录一个审批步骤的名称、负责角色和是否允许申请人自己审批。 */
public record FlowNodeDTO(
        @NotBlank @Size(max = 40) String name,
        @NotBlank @Size(max = 32) String role,
        boolean allowSelf) {}
