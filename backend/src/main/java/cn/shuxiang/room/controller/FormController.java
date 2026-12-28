package cn.shuxiang.room.controller;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.form.FormDefinitionRequest;
import cn.shuxiang.room.dto.form.FormEntryRequest;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FormService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 管理在线表单。例如一份赠书登记表对应一条 form_def，三位读者各填一次就有三条 form_entry。每条记录保留提交时的字段和答案。 */
@RestController
@RequestMapping("/api")
public class FormController {
    /** 处理表单设计、提交和填报记录查询。 */
    private final FormService service;

    public FormController(FormService service) {
        this.service = service;
    }

    /** 设计和修改表单所需的权限。 */
    private static final String EDIT = "hasAuthority('form.edit')";

    /** 查看表单和提交答案所需的权限。 */
    private static final String READ = "hasAuthority('form.read')";

    /** 按权限获取表单及关联流程。普通填报人只能选择已经发布的表单。 */
    @GetMapping("/forms")
    @PreAuthorize(READ)
    public Result<List<Row>> list(@AuthenticationPrincipal Actor actor) {
        return Result.success(service.list(actor));
    }

    /** 新增表单定义，返回表单主键。只有提交答案时才会生成填报记录。 */
    @PostMapping("/forms")
    @PreAuthorize(EDIT)
    public Result<Map<String, Long>> create(
            @AuthenticationPrincipal Actor actor, @RequestBody @Valid FormDefinitionRequest d) {
        return Result.success(service.create(actor, d));
    }

    /** 按 rev 更新定义及发布状态，旧填报仍按照各自的字段快照展示。 */
    @PutMapping("/forms/{id}")
    @PreAuthorize(EDIT)
    public Result<Void> update(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody FormDefinitionRequest d) {
        service.update(id, actor, d);
        return Result.success();
    }

    /** 核对版本后保存答案快照。绑定流程时同步创建审批实例，任一环节失败都不保留半份记录。 */
    @PostMapping("/forms/{id}/entries")
    @PreAuthorize(READ)
    public Result<Map<String, Object>> fill(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody FormEntryRequest input) {
        return Result.success(service.fill(id, actor, input));
    }

    /** 分页读取历史填报。表单设计人员可查全部记录，普通用户只可查本人提交的数据。 */
    @GetMapping("/entries")
    @PreAuthorize(READ)
    public Result<PageResult> entries(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(required = false) Long formId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.success(service.entries(actor, formId, page, size));
    }
}
