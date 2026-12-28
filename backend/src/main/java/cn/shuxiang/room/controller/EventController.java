package cn.shuxiang.room.controller;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.event.EventRequest;
import cn.shuxiang.room.dto.event.SignupRequest;
import cn.shuxiang.room.dto.event.SubmitEventRequest;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.EventService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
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

/** 阅读活动从草稿、提审到报名与签到的接口。reading_event 存放场次，signup 关联活动和读者。 */
@RestController
@RequestMapping("/api/events")
public class EventController {
    /** 处理阅读活动、报名和签到的业务。 */
    private final EventService service;

    public EventController(EventService service) {
        this.service = service;
    }

    /** 查看阅读活动所需的权限。 */
    private static final String READ = "hasAuthority('event.read')";

    /** 创建、修改和提交活动审批所需的权限。 */
    private static final String EDIT = "hasAuthority('event.edit')";

    /** 管理报名名单和办理签到所需的权限。 */
    private static final String ATTEND = "hasAuthority('event.attend')";

    /** 按角色限制可见场次，汇总报名与签到情况。读者可以判断自己是否已报名，无需读取他人名单。 */
    @GetMapping
    @PreAuthorize(READ)
    public Result<PageResult> list(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "9") int size) {
        return Result.success(service.list(actor, q, state, mine, page, size));
    }

    /** 新活动从草稿开始，creator_id 取自当前登录账号。审批通过后才开放报名。 */
    @PostMapping
    @PreAuthorize(EDIT)
    public Result<Row> create(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody EventRequest e) {
        return Result.success(service.create(actor, e));
    }

    /** 核对版本及可编辑状态再更新活动，防止旧页面覆盖已经送审的内容。 */
    @PutMapping("/{id}")
    @PreAuthorize(EDIT)
    public Result<Row> update(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody EventRequest e) {
        return Result.success(service.update(id, actor, e));
    }

    /** 锁定并核对活动，发起 EVENT 流程。申请与待审状态在同一事务提交，返回审批实例编号。 */
    @PostMapping("/{id}/submit")
    @PreAuthorize(EDIT)
    public Result<Map<String, Long>> submit(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody SubmitEventRequest s) {
        return Result.success(service.submit(id, actor, s));
    }

    /** 撤销场次前检查已有的签到记录，避免把已经有人参加的活动当成临时取消。 */
    @PostMapping("/{id}/cancel")
    @PreAuthorize(EDIT)
    public Result<Void> cancel(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        service.cancel(id, actor);
        return Result.success();
    }

    /** 按活动状态和开始时间判断能否手动结束。结束后保留报名与签到明细。 */
    @PostMapping("/{id}/finish")
    @PreAuthorize(EDIT)
    public Result<Void> finish(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        service.finish(id, actor);
        return Result.success();
    }

    /** 按活动编号查询名单，联查借阅证、报名时间和签到时间。需要签到管理权限。 */
    @GetMapping("/{id}/signups")
    @PreAuthorize(ATTEND)
    public Result<List<Row>> signups(@PathVariable long id) {
        return Result.success(service.signups(id));
    }

    /** 导出指定场次的签到名单并留痕。导出权限和查看活动权限分开控制。 */
    @GetMapping("/{id}/export")
    @PreAuthorize("hasAuthority('event.attend') and hasAuthority('report.export')")
    public ResponseEntity<byte[]> export(
            @PathVariable long id, @AuthenticationPrincipal Actor actor) {
        return service.export(id, actor);
    }

    /** 报名入口。路径中的 id 是活动编号。读者可以自己报名，工作人员代办时还要在请求体中提交 memberId。成功后返回报名记录的编号。 */
    @PostMapping("/{id}/signups")
    @PreAuthorize("hasAnyAuthority('event.attend','self')")
    public Result<Map<String, Long>> register(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @RequestBody SignupRequest input) {
        return Result.success(service.register(id, actor, input));
    }

    /** 馆员可代办，读者只能取消本人报名。仅删除未签到记录，成功后自然释放一个名额。 */
    @DeleteMapping("/{id}/signups/{memberId}")
    @PreAuthorize("hasAnyAuthority('event.attend','self')")
    public Result<Void> remove(
            @PathVariable long id,
            @PathVariable long memberId,
            @AuthenticationPrincipal Actor actor) {
        service.remove(id, memberId, actor);
        return Result.success();
    }

    /**
     * 现场签到。例如 /api/events/8/signups/12/check-in 中，8 是活动编号，12 是读者编号。{@code @PathVariable} 分别把两个数字交给
     * id 和 memberId。签到成功后页面重新加载名单。
     */
    @PostMapping("/{id}/signups/{memberId}/check-in")
    @PreAuthorize(ATTEND)
    public Result<Void> checkIn(
            @PathVariable long id,
            @PathVariable long memberId,
            @AuthenticationPrincipal Actor actor) {
        service.checkIn(id, memberId, actor);
        return Result.success();
    }
}
