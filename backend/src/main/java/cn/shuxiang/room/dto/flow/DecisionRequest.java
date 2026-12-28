package cn.shuxiang.room.dto.flow;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * stepNo 必须等于当前待办节点。action 为同意、驳回或撤回，驳回时须填写 comment。
 *
 * @param stepNo 办理人看到的步骤号，从 1 开始。已经处理的旧步骤不能再推进一次
 * @param action APPROVE 通过，REJECT 驳回，WITHDRAW 撤回
 * @param comment 处理意见，驳回时须说明原因
 */
public record DecisionRequest(
        @Min(1) int stepNo,
        @NotNull @Pattern(regexp = "APPROVE|REJECT|WITHDRAW") String action,
        @Size(max = 500) String comment) {}
