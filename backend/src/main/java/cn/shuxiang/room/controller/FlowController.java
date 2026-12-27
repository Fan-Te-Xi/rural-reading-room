package cn.shuxiang.room.controller;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.flow.DecisionRequest;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FlowService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 管理流程模板和审批中心。模板规定今后怎么审，实例保存每次实际审批时采用的节点与内容。 */
@RestController
@RequestMapping("/api")
public class FlowController {
    private final FlowService service;

    public FlowController(FlowService service) {
        this.service = service;
    }

    static final String TEMPLATE_EDIT = "hasAuthority('flow.edit')";

    /** 按使用者权限筛出可用于活动、表单或流程管理的模板。 */
    @GetMapping("/flow-templates")
    @PreAuthorize("hasAnyAuthority('event.edit','form.edit','flow.edit')")
    public List<Row> templates(@AuthenticationPrincipal Actor actor) {
        return service.templates(actor);
    }

    /** 列出可承担审核任务的角色，供流程设计器的角色下拉框使用。 */
    @GetMapping("/review-roles")
    @PreAuthorize(TEMPLATE_EDIT)
    public List<Row> roles() {
        return service.roles();
    }

    /** 校验节点和审核角色后保存模板，返回供活动或表单关联的编号。 */
    @PostMapping("/flow-templates")
    @PreAuthorize(TEMPLATE_EDIT)
    public Map<String, Long> create(
            @AuthenticationPrincipal Actor actor, @RequestBody @Valid FlowTemplateRequest t) {
        return service.create(actor, t);
    }

    /** 更新模板版本，保留原业务用途。停用前检查是否仍有已发布表单依赖它。 */
    @PutMapping("/flow-templates/{id}")
    @PreAuthorize(TEMPLATE_EDIT)
    public void edit(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @RequestBody @Valid FlowTemplateRequest t) {
        service.edit(id, actor, t);
    }

    /** 按待办、已办、本人发起或全部可见记录分页。查询条件由后端根据账号和角色决定。 */
    @GetMapping("/flows")
    public Store.Page flows(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "all") String tab,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.flows(actor, tab, page, size);
    }

    /** 先核验访问范围，再返回申请快照及逐步处理记录，防止通过猜测编号读取他人材料。 */
    @GetMapping("/flows/{id}")
    public Row detail(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        return service.detail(id, actor);
    }

    /** 接收审批动作，将当前账号、实例编号和预期节点交给引擎统一校验与提交。 */
    @PostMapping("/flows/{id}/decision")
    public void decide(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @RequestBody @Valid DecisionRequest d) {
        service.decide(id, actor, d);
    }
}
