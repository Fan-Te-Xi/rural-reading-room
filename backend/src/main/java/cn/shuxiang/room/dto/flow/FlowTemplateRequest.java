package cn.shuxiang.room.dto.flow;

import cn.shuxiang.room.service.FlowEngine.Node;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * purpose 区分 EVENT 与 FORM，nodes 的顺序就是办理顺序，rev 用于防止覆盖别人的修改。
 *
 * @param name 流程模板名称
 * @param purpose EVENT 用于阅读活动，FORM 用于在线表单
 * @param nodes 按先后顺序排列的审批节点，每项指定负责的角色
 * @param enabled 停用后不再接受新申请
 * @param rev 编辑页面读取的模板版本
 */
public record FlowTemplateRequest(
        @NotBlank @Size(max = 60) String name,
        @NotNull @Pattern(regexp = "EVENT|FORM") String purpose,
        @NotEmpty @Size(max = 10) List<@NotNull @Valid Node> nodes,
        boolean enabled,
        Integer rev) {}
