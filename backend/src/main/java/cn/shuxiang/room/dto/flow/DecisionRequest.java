package cn.shuxiang.room.dto.flow;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 办理审批任务时提交的步骤、操作和意见。
 *
 * @param stepNo 办理人看到的步骤号，从 1 开始。已经处理的旧步骤不能再推进一次
 * @param action APPROVE 通过，REJECT 驳回，WITHDRAW 撤回
 * @param comment 处理意见，驳回时须说明原因
 */
public record DecisionRequest(
        // 当前审批步骤的序号，从 1 开始。
        @Min(1) int stepNo,

        // 审批操作，可选通过、驳回或撤回。
        @NotNull @Pattern(regexp = "APPROVE|REJECT|WITHDRAW") String action,

        // 审批意见，驳回时必填。
        @Size(max = 500) String comment) {}
