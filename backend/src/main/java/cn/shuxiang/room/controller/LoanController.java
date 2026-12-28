package cn.shuxiang.room.controller;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.loan.CheckoutRequest;
import cn.shuxiang.room.dto.loan.RenewRequest;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.LoanService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 借阅接口。{@code @RestController} 让 Spring 接收浏览器请求并把返回的借单转成 JSON。类上的 {@code @RequestMapping} 指定公共前缀
 * /api，方法上的路径接在它后面。
 */
@RestController
@RequestMapping("/api")
public class LoanController {
    // Spring 会把已经创建好的 LoanService 传给构造方法，页面无需自己创建业务对象。
    private final LoanService service;

    public LoanController(LoanService service) {
        this.service = service;
    }

    // 查看台账和实际办理借还分属两个权限，有查看权限不代表能改库存。
    private static final String READ = "hasAuthority('loan.read')";
    private static final String EDIT = "hasAuthority('loan.edit')";

    /**
     * 馆员查询借阅台账。例如 GET /api/loans?state=active&amp;page=1 只看第一页在借记录。 {@code @RequestParam}
     * 从网址的查询部分取值，defaultValue 表示没填时采用的值。
     *
     * @param q 书名、条码、证号或读者姓名的一部分
     * @param state all 全部、active 在借、returned 已还、due 今天到期、overdue 逾期
     * @param memberId 若只看某位读者则传其主键，不填则不限定读者
     * @param page 从 1 开始的页码
     * @param size 每页条数，默认 10 条
     * @return 当前页数据、总条数、页码和每页条数
     */
    @GetMapping("/loans")
    @PreAuthorize(READ)
    public Result<PageResult> loans(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(required = false) Long memberId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.success(service.loans(q, state, memberId, page, size));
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
    public Result<PageResult> self(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.success(service.self(actor, state, page, size));
    }

    /**
     * 借书弹窗的 save 方法发送 POST /api/loans。可从这里开始在 IDEA 里打断点。
     *
     * <p>{@code @PostMapping} 匹配提交地址，{@code @PreAuthorize} 检查经办人是否有借出权限。
     * {@code @AuthenticationPrincipal} 提供当前登录人，{@code @RequestBody} 把 JSON 转成 CheckoutRequest，
     * {@code @Valid} 按请求类里的注解检查两个编号。校验通过后交给 {@link LoanService#borrow}。
     *
     * @param actor 当前登录的经办人，由 Spring Security 注入，不能由浏览器指定
     * @param input 读者借阅证号和具体一册书的馆藏码
     * @return 新借阅单及书名、读者、借出时间和应还日
     */
    @PostMapping("/loans")
    @PreAuthorize(EDIT)
    public Result<Row> borrow(
            @AuthenticationPrincipal Actor actor, @Valid @RequestBody CheckoutRequest input) {
        return Result.success(service.borrow(actor, input));
    }

    /**
     * 还书弹窗发送 POST /api/loans/773/return，{@code @PathVariable} 会从路径中取出数字 773。
     *
     * @param id 这一次借阅的单号，不是书目编号或实物条码
     * @param actor 当前办理归还的馆员
     * @return 归还后的借单，包含还书时间和书架位置
     */
    @PostMapping("/loans/{id}/return")
    @PreAuthorize(EDIT)
    public Result<Row> giveBack(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        return Result.success(service.giveBack(id, actor));
    }

    /**
     * 馆员可代办，读者只能给自己的借单续借。接口先检查角色权限，业务层再核对这张借单属于谁。
     *
     * @param id 借阅单号
     * @param actor 当前登录的读者或馆员
     * @param input 页面上显示的旧续借次数，用于识别重复提交
     * @return 更新了应还日和续借次数的借单
     */
    @PostMapping("/loans/{id}/renew")
    @PreAuthorize("hasAnyAuthority('loan.edit','self')")
    public Result<Row> renew(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody RenewRequest input) {
        return Result.success(service.renew(id, actor, input));
    }
}
