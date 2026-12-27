package cn.shuxiang.room.controller;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.loan.CheckoutRequest;
import cn.shuxiang.room.dto.loan.RenewRequest;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.LoanService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 借阅管理的服务端入口。每笔 loan 关联一张借阅证和一册 copy。借出、归还和续借使用独立事务。 */
@RestController
@RequestMapping("/api")
public class LoanController {
    private final LoanService service;

    public LoanController(LoanService service) {
        this.service = service;
    }

    private static final String READ = "hasAuthority('loan.read')";
    private static final String EDIT = "hasAuthority('loan.edit')";

    /** 供馆员按条件分页查看借阅明细，联查图书、馆藏码和借阅人。 */
    @GetMapping("/loans")
    @PreAuthorize(READ)
    public Store.Page loans(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(required = false) Long memberId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.loans(q, state, memberId, page, size);
    }

    /** 沿用列表的筛选条件导出 CSV，另行检查导出权限并记录操作。 */
    @GetMapping("/loans/export")
    @PreAuthorize("hasAuthority('loan.read') and hasAuthority('report.export')")
    public org.springframework.http.ResponseEntity<byte[]> export(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(required = false) Long memberId) {
        return service.export(actor, q, state, memberId);
    }

    /** 读者端从登录身份取得 memberId，不能通过请求参数指定其他读者。 */
    @GetMapping("/self/loans")
    @PreAuthorize("hasAuthority('self')")
    public Store.Page self(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.self(actor, state, page, size);
    }

    /**
     * 借书登记入口，对应前端 CheckoutDialog.vue 的 save 方法。 前端调用 POST /api/loans，Spring 在进入方法前核验 loan.edit
     * 权限与输入格式。 事务覆盖库存、借阅单和日志，写入失败时一起回滚。
     *
     * @param actor 当前登录的经办人，由 Spring Security 注入，不能由浏览器指定
     * @param input 读者借阅证号和具体一册书的馆藏码
     * @return 新借阅单及书名、读者、借出时间和应还日
     */
    @PostMapping("/loans")
    @PreAuthorize(EDIT)
    public Row borrow(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody CheckoutRequest input) {
        return service.borrow(actor, input);
    }

    /** 根据借阅单编号登记归还人和时间，清空在借唯一键，并把对应复本恢复为在架。 */
    @PostMapping("/loans/{id}/return")
    @PreAuthorize(EDIT)
    public Row giveBack(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        return service.giveBack(id, actor);
    }

    /** 核验借阅归属与续借资格。从原应还日延长一个借期，保留原借出日期，并递增已续借次数。 */
    @PostMapping("/loans/{id}/renew")
    @PreAuthorize("hasAnyAuthority('loan.edit','self')")
    public Row renew(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody RenewRequest input) {
        return service.renew(id, actor, input);
    }
}
