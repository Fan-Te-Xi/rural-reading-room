package cn.shuxiang.room;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import java.time.LocalDate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class LoanController {
    private final Store db;
    private static final String READ = "hasAuthority('loan.read')";
    private static final String EDIT = "hasAuthority('loan.edit')";
    static final String SELECT = """
        select l.id,l.copy_id,l.member_id,l.borrowed_at,l.due_date,l.renewed,l.returned_at,
            c.barcode,b.id as book_id,b.title,b.author,b.category,b.shelf,m.card_no,m.name,
            case when l.returned_at is not null then 'RETURNED'
            when l.due_date<? then 'OVERDUE' else 'BORROWED' end as state
        from loan l join copy c on c.id=l.copy_id join book b on b.id=c.book_id
            join member m on m.id=l.member_id
        """;
    public LoanController(Store db) { this.db = db; }

    private record Filter(String sql, Object[] args) {}
    private Filter filter(String q, String state, Long memberId) {
        String term = Store.search(q);
        var params = new ArrayList<Object>(List.of(db.today(),term,term,term,term));
        String sql = SELECT + """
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
            case "overdue" -> { sql += " and l.returned_at is null and l.due_date<?"; params.add(db.today()); }
            case "due" -> { sql += " and l.returned_at is null and l.due_date=?"; params.add(db.today()); }
            case "all" -> { }
            default -> Problem.check(false,"未知借阅状态");
        }
        return new Filter(sql,params.toArray());
    }

    @GetMapping("/loans")
    @PreAuthorize(READ)
    public Store.Page loans(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="all") String state,
            @RequestParam(required=false) Long memberId,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        Filter f = filter(q,state,memberId);
        return db.page(f.sql, "overdue".equals(state) ? "l.due_date,l.id" : "l.borrowed_at desc,l.id desc",page,size,f.args);
    }

    @GetMapping("/loans/export")
    @PreAuthorize("hasAuthority('loan.read') and hasAuthority('report.export')")
    public org.springframework.http.ResponseEntity<byte[]> export(@AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue="") String q,@RequestParam(defaultValue="all") String state,
            @RequestParam(required=false) Long memberId) {
        Filter f = filter(q,state,memberId);
        var result = db.rows(f.sql+" order by l.borrowed_at desc,l.id desc limit 10001",f.args);
        Problem.check(result.size()<=10000,"单次最多导出一万条，请缩小查询范围");
        var file = new Csv("书名","馆藏码","读者","借阅证号","借出时间","应还日期","实际归还","续借次数","状态");
        for (var r:result) file.add(r.str("title"),r.str("barcode"),r.str("name"),r.str("cardNo"),
            r.time("borrowedAt"),r.date("dueDate"),r.time("returnedAt"),r.num("renewed"),
            switch (r.str("state")) { case "OVERDUE" -> "逾期"; case "RETURNED" -> "已还"; default -> "在借"; });
        db.audit(actor,"导出借阅",result.size()+" 条");
        return file.send("loans-"+db.today());
    }

    @GetMapping("/self/loans")
    @PreAuthorize("hasAuthority('self')")
    public Store.Page self(@AuthenticationPrincipal Actor actor,@RequestParam(defaultValue="all") String state,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        return loans("",state,actor.readerId(),page,size);
    }

    public record Checkout(@NotBlank @Size(max=32) String cardNo,@NotBlank @Size(max=40) String barcode) {}

    @PostMapping("/loans")
    @PreAuthorize(EDIT)
    @Transactional
    public Row borrow(@AuthenticationPrincipal Actor actor,@Valid @RequestBody Checkout input) {
        Row settings = db.settings();
        // Lock the member before counting active loans to serialize concurrent checkouts on one card.
        Row m = db.find("select * from member where card_no=? for update",input.cardNo.strip().toUpperCase(Locale.ROOT));
        Problem.check(m!=null,"未找到该借阅证");
        Problem.check(m.flag("active"),"借阅证已停用");
        checkOverdue(m.id(),settings);
        Problem.check(db.count("select count(*) from loan where member_id=? and returned_at is null",m.id())
            < settings.num("loanLimit"),"已达到借阅上限，请先还书");
        Row copy = db.find("select * from copy where barcode=? for update",input.barcode.strip().toUpperCase(Locale.ROOT));
        Problem.check(copy!=null,"馆藏码不存在");
        if (!"AVAILABLE".equals(copy.str("state"))) throw Problem.conflict("此册已借出、维修中或已注销");
        db.change("update copy set state='ON_LOAN' where id=? and state='AVAILABLE'",copy.id());
        long id = db.insert("""
            insert into loan(copy_id,member_id,borrowed_at,due_date,issued_by,open_copy_id)
            values(?,?,?,?,?,?)
            """,copy.id(),m.id(),db.now(),db.today().plusDays(settings.num("loanDays")),actor.id(),copy.id());
        db.audit(actor,"借出图书",copy.str("barcode") + " → " + m.str("cardNo"));
        return db.one(SELECT + " where l.id=?",db.today(),id);
    }

    private void checkOverdue(long memberId, Row settings) {
        if (settings.flag("blockOverdue")) {
            Problem.check(db.count("select count(*) from loan where member_id=? and returned_at is null and due_date<?",
                memberId,db.today())==0,"该读者还有逾期未还图书，请先归还");
        }
    }

    @PostMapping("/loans/{id}/return")
    @PreAuthorize(EDIT)
    @Transactional
    public Row giveBack(@PathVariable long id,@AuthenticationPrincipal Actor actor) {
        Row loan = db.one("select * from loan where id=? for update",id);
        if (loan.get("returnedAt") != null) throw Problem.conflict("这本书已归还，无需重复办理");
        db.change("update loan set returned_at=?,received_by=?,open_copy_id=null where id=? and returned_at is null",
            db.now(),actor.id(),id);
        db.change("update copy set state='AVAILABLE' where id=? and state='ON_LOAN'",loan.num("copyId"));
        db.audit(actor,"归还图书","借阅单 #" + id);
        return db.one(SELECT + " where l.id=?",db.today(),id);
    }

    public record Renew(@NotNull @Min(0) Integer renewed) {}

    @PostMapping("/loans/{id}/renew")
    @PreAuthorize("hasAnyAuthority('loan.edit','self')")
    @Transactional
    public Row renew(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody Renew input) {
        Row loan = db.one("select * from loan where id=? for update",id);
        Problem.allow(actor.can("loan.edit") || Objects.equals(actor.memberId(),loan.num("memberId")));
        Row settings = db.settings();
        Problem.check(db.one("select active from member where id=?",loan.num("memberId")).flag("active"),"借阅证已停用");
        LocalDate due = loan.date("dueDate");
        Problem.check(loan.get("returnedAt")==null && !due.isBefore(db.today()),"已还或逾期的书不能续借");
        checkOverdue(loan.num("memberId"),settings);
        Problem.check(loan.num("renewed")<settings.num("renewLimit"),"已达续借次数上限");
        db.change("update loan set due_date=?,renewed=renewed+1 where id=? and renewed=?",
            due.plusDays(settings.num("loanDays")),id,input.renewed());
        db.audit(actor,"续借图书","借阅单 #" + id);
        return db.one(SELECT + " where l.id=?",db.today(),id);
    }
}
