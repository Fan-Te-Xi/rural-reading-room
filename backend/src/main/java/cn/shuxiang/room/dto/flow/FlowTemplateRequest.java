package cn.shuxiang.room.dto.flow;


import cn.shuxiang.room.service.FlowEngine.Node;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.*;

/** purpose 区分 EVENT 与 FORM，nodes 的顺序就是办理顺序，rev 用于防止覆盖别人的修改。 */
public record FlowTemplateRequest(
        @NotBlank @Size(max = 60) String name,
        @NotNull @Pattern(regexp = "EVENT|FORM") String purpose,
        @NotEmpty @Size(max = 10) List<@NotNull @Valid Node> nodes,
        boolean enabled,
        Integer rev) {}
