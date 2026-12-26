package cn.shuxiang.room;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

/** 借阅管理的服务端入口。每笔 loan 关联一张借阅证和一册 copy。借出、归还和续借使用独立事务。 */
@RestController
@RequestMapping("/api")
public class LoanController {
    private final Store db;
    // 权限常量由 @PreAuthorize 在接口调用前判断。查台账和实际经办借还分开授权。
    private static final String READ = "hasAuthority('loan.read')";
    private static final String EDIT = "hasAuthority('loan.edit')";
    // 先判断实际归还时间，再判断应还日。逾期是查询时计算的状态，跨天后无需定时更新全表。
    static final String SELECT =
            """
            select l.id,l.copy_id,l.member_id,l.borrowed_at,l.due_date,l.renewed,l.returned_at,
                c.barcode,b.id as book_id,b.title,b.author,b.category,b.shelf,m.card_no,m.name,
                case when l.returned_at is not null then 'RETURNED'
                when l.due_date<? then 'OVERDUE' else 'BORROWED' end as state
            from loan l join copy c on c.id=l.copy_id join book b on b.id=c.book_id
                join member m on m.id=l.member_id
            """;

    public LoanController(Store db) {
        this.db = db;
    }

    /** 保存查询条件和对应绑定参数，确保列表展示与 CSV 导出的筛选口径一致。 */
    private record Filter(String sql, Object[] args) {}

    /** 按书名、馆藏码、证号、读者和借阅状态组合条件。memberId 有值时进一步限制到该读者。 */
    private Filter filter(String q, String state, Long memberId) {
        String term = Store.search(q);
        var params = new ArrayList<Object>(List.of(db.today(), term, term, term, term));
        String sql =
                SELECT
                        + """
where (lower(c.barcode) like ? escape '!' or lower(b.title) like ? escape '!'
    or lower(m.card_no) like ? escape '!' or lower(m.name) like ? escape '!')
""";
        if (memberId != null) {
            sql += " and l.member_id=?";
            params.add(memberId);
        }
        switch (state) {
            case "active" -> sql += " and l.returned_at is null";
            case "returned" -> sql += " and l.returned_at is not null";
            case "overdue" -> {
                sql += " and l.returned_at is null and l.due_date<?";
                params.add(db.today());
            }
            case "due" -> {
                sql += " and l.returned_at is null and l.due_date=?";
                params.add(db.today());
            }
            case "all" -> {}
            default -> Problem.check(false, "未知借阅状态");
        }
        return new Filter(sql, params.toArray());
    }

    /** 供馆员按条件分页查看借阅明细，联查图书、馆藏码和借阅人。 */
    @GetMapping("/loans")
    @PreAuthorize(READ)
    public Store.Page loans(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(required = false) Long memberId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Filter f = filter(q, state, memberId);
        return db.page(
                f.sql,
                "overdue".equals(state) ? "l.due_date,l.id" : "l.borrowed_at desc,l.id desc",
                page,
                size,
                f.args);
    }

    /** 沿用列表的筛选条件导出 CSV，另行检查导出权限并记录操作。 */
    @GetMapping("/loans/export")
    @PreAuthorize("hasAuthority('loan.read') and hasAuthority('report.export')")
    public org.springframework.http.ResponseEntity<byte[]> export(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(required = false) Long memberId) {
        Filter f = filter(q, state, memberId);
        var result = db.rows(f.sql + " order by l.borrowed_at desc,l.id desc limit 10001", f.args);
        Problem.check(result.size() <= 10000, "单次最多导出一万条，请缩小查询范围");
        var file = new Csv("书名", "馆藏码", "读者", "借阅证号", "借出时间", "应还日期", "实际归还", "续借次数", "状态");
        for (var r : result)
            file.add(
                    r.str("title"),
                    r.str("barcode"),
                    r.str("name"),
                    r.str("cardNo"),
                    r.time("borrowedAt"),
                    r.date("dueDate"),
                    r.time("returnedAt"),
                    r.num("renewed"),
                    switch (r.str("state")) {
                        case "OVERDUE" -> "逾期";
                        case "RETURNED" -> "已还";
                        default -> "在借";
                    });
        db.audit(actor, "导出借阅", result.size() + " 条");
        return file.send("loans-" + db.today());
    }

    /** 读者端从登录身份取得 memberId，不能通过请求参数指定其他读者。 */
    @GetMapping("/self/loans")
    @PreAuthorize("hasAuthority('self')")
    public Store.Page self(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return loans("", state, actor.readerId(), page, size);
    }

    /** cardNo 为读者借阅证号，barcode 为本次借走的那一册馆藏码。ISBN 无法区分同一本书的多册实物。 */
    public record Checkout(
            @NotBlank @Size(max = 32) String cardNo, @NotBlank @Size(max = 40) String barcode) {}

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
    @Transactional
    public Row borrow(@AuthenticationPrincipal Actor actor, @Valid @RequestBody Checkout input) {
        Row settings = db.settings();
        // 先锁借阅证再统计在借册数，避免同一读者在两个窗口同时借书突破上限。
        Row m =
                db.find(
                        "select * from member where card_no=? for update",
                        input.cardNo.strip().toUpperCase(Locale.ROOT));
        Problem.check(m != null, "未找到该借阅证");
        Problem.check(m.flag("active"), "借阅证已停用");
        checkOverdue(m.id(), settings);
        Problem.check(
                db.count(
                                "select count(*) from loan where member_id=? and returned_at is"
                                    + " null",
                                m.id())
                        < settings.num("loanLimit"),
                "已达到借阅上限，请先还书");
        // 借阅证锁保护个人上限，复本锁保护实物。两名读者同时借同一册时，后到者会读到在借状态。
        Row copy =
                db.find(
                        "select * from copy where barcode=? for update",
                        input.barcode.strip().toUpperCase(Locale.ROOT));
        Problem.check(copy != null, "馆藏码不存在");
        if (!"AVAILABLE".equals(copy.str("state"))) throw Problem.conflict("此册已借出、维修中或已注销");
        db.change("update copy set state='ON_LOAN' where id=? and state='AVAILABLE'", copy.id());
        // open_copy_id 与 copy_id 同值且唯一，即使出现并发写入，也不能为同一册创建两笔在借记录。
        long id =
                db.insert(
                        """
insert into loan(copy_id,member_id,borrowed_at,due_date,issued_by,open_copy_id)
values(?,?,?,?,?,?)
""",
                        copy.id(),
                        m.id(),
                        db.now(),
                        db.today().plusDays(settings.num("loanDays")),
                        actor.id(),
                        copy.id());
        db.audit(actor, "借出图书", copy.str("barcode") + " → " + m.str("cardNo"));
        return db.one(SELECT + " where l.id=?", db.today(), id);
    }

    /** 仅在书屋设置禁止逾期借阅时检查尚未归还且已过应还日的记录。到期当天仍可正常归还。 */
    private void checkOverdue(long memberId, Row settings) {
        if (settings.flag("blockOverdue")) {
            Problem.check(
                    db.count(
                                    "select count(*) from loan where member_id=? and returned_at is"
                                        + " null and due_date<?",
                                    memberId,
                                    db.today())
                            == 0,
                    "该读者还有逾期未还图书，请先归还");
        }
    }

    /** 根据借阅单编号登记归还人和时间，清空在借唯一键，并把对应复本恢复为在架。 */
    @PostMapping("/loans/{id}/return")
    @PreAuthorize(EDIT)
    @Transactional
    public Row giveBack(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        Row loan = db.one("select * from loan where id=? for update", id);
        if (loan.get("returnedAt") != null) throw Problem.conflict("这本书已归还，无需重复办理");
        // 仅清空 open_copy_id 以释放唯一键，保留 copy_id 追溯这册书以前借给了谁。
        db.change(
                "update loan set returned_at=?,received_by=?,open_copy_id=null where id=? and"
                    + " returned_at is null",
                db.now(),
                actor.id(),
                id);
        db.change(
                "update copy set state='AVAILABLE' where id=? and state='ON_LOAN'",
                loan.num("copyId"));
        db.audit(actor, "归还图书", "借阅单 #" + id);
        return db.one(SELECT + " where l.id=?", db.today(), id);
    }

    /** renewed 是页面上看到的已续借次数。两次提交同一旧值时，只有第一次可以成功。 */
    public record Renew(@NotNull @Min(0) Integer renewed) {}

    /** 核验借阅归属与续借资格。从原应还日延长一个借期，保留原借出日期，并递增已续借次数。 */
    @PostMapping("/loans/{id}/renew")
    @PreAuthorize("hasAnyAuthority('loan.edit','self')")
    @Transactional
    public Row renew(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody Renew input) {
        Row loan = db.one("select * from loan where id=? for update", id);
        Problem.allow(
                actor.can("loan.edit") || Objects.equals(actor.memberId(), loan.num("memberId")));
        Row settings = db.settings();
        Problem.check(
                db.one("select active from member where id=?", loan.num("memberId")).flag("active"),
                "借阅证已停用");
        LocalDate due = loan.date("dueDate");
        Problem.check(loan.get("returnedAt") == null && !due.isBefore(db.today()), "已还或逾期的书不能续借");
        checkOverdue(loan.num("memberId"), settings);
        Problem.check(loan.num("renewed") < settings.num("renewLimit"), "已达续借次数上限");
        // 用已续借次数作为并发条件，防止连续点击两次导致借期被延长两次。
        db.change(
                "update loan set due_date=?,renewed=renewed+1 where id=? and renewed=?",
                due.plusDays(settings.num("loanDays")),
                id,
                input.renewed());
        db.audit(actor, "续借图书", "借阅单 #" + id);
        return db.one(SELECT + " where l.id=?", db.today(), id);
    }
}
