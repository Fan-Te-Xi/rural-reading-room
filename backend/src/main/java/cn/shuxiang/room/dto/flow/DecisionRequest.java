package cn.shuxiang.room.dto.flow;



import jakarta.validation.constraints.*;

import java.util.*;

/** stepNo 必须等于当前待办节点。action 为同意、驳回或撤回，驳回时须填写 comment。 */
public record DecisionRequest(
        @Min(1) int stepNo,
        @NotNull @Pattern(regexp = "APPROVE|REJECT|WITHDRAW") String action,
        @Size(max = 500) String comment) {}
