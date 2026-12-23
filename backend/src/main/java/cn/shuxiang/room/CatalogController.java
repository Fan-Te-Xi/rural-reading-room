package cn.shuxiang.room;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final Store db;
    public CatalogController(Store db) { this.db = db; }

    public record BookInput(@NotBlank @Size(max=120) String title, @NotBlank @Size(max=80) String author,
        @Size(max=25) String isbn, @Size(max=100) String publisher,
        @NotBlank @Size(max=30) String category, @NotBlank @Size(max=50) String shelf,
        @Min(1) @Max(100) Integer quantity, Integer rev) {
        String normalizedIsbn() {
            if (isbn == null || isbn.isBlank()) return null;
            String code = isbn.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
            Problem.check(code.matches("(\\d{9}[\\dX]|\\d{13})"), "请输入 10 位或 13 位 ISBN，也可留空");
            return code;
        }
    }

    static final String BOOKS = """
        select b.*,coalesce(inventory.total,0) as total,coalesce(inventory.available,0) as available,
            coalesce(inventory.on_loan,0) as on_loan from book b
        left join (select book_id,count(*) as total,
            sum(case when state='AVAILABLE' then 1 else 0 end) as available,
            sum(case when state='ON_LOAN' then 1 else 0 end) as on_loan
            from copy where state<>'RETIRED' group by book_id) inventory on inventory.book_id=b.id
        """;

    @GetMapping("/books")
    @PreAuthorize("hasAuthority('book.read')")
    public Store.Page books(@RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String category,
            @RequestParam(defaultValue="false") boolean available,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        String term = Store.search(q);
        String select = BOOKS + """
            where (lower(b.title) like ? escape '!' or lower(b.author) like ? escape '!'
               or lower(b.isbn) like ? escape '!' or exists
                  (select 1 from copy c where c.book_id=b.id and lower(c.barcode) like ? escape '!'))
               and (?='' or b.category=?) and (?=false or inventory.available>0)
            """;
        return db.page(select,"b.id desc",page,size,term,term,term,term,category,category,available);
    }

    @GetMapping("/books/categories")
    @PreAuthorize("hasAuthority('book.read')")
    public List<String> categories() {
        return db.rows("select distinct category from book order by category").stream().map(r -> r.str("category")).toList();
    }

    @GetMapping("/books/{id}")
    @PreAuthorize("hasAuthority('book.read')")
    public Row book(@PathVariable long id) {
        Row book = db.one(BOOKS + " where b.id=?",id);
        book.put("copies",db.rows("select id,barcode,state,created_at from copy where book_id=? order by id",id));
        return book;
    }

    @PostMapping("/books")
    @PreAuthorize("hasAuthority('book.edit')")
    @Transactional
    public Row addBook(@AuthenticationPrincipal Actor actor,@Valid @RequestBody BookInput input) {
        long id = db.insert("""
            insert into book(title,author,isbn,publisher,category,shelf,created_at) values(?,?,?,?,?,?,?)
            """,input.title.strip(),input.author.strip(),input.normalizedIsbn(),clean(input.publisher),
            input.category.strip(),input.shelf.strip(),db.now());
        insertCopies(id, input.quantity == null ? 1 : input.quantity, "");
        db.audit(actor,"图书入库",input.title);
        return book(id);
    }

    @PutMapping("/books/{id}")
    @PreAuthorize("hasAuthority('book.edit')")
    @Transactional
    public Row editBook(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody BookInput input) {
        db.change("""
            update book set title=?,author=?,isbn=?,publisher=?,category=?,shelf=?,rev=rev+1 where id=? and rev=?
            """,input.title.strip(),input.author.strip(),input.normalizedIsbn(),clean(input.publisher),
            input.category.strip(),input.shelf.strip(),id,input.rev);
        db.audit(actor,"编辑书目",input.title);
        return book(id);
    }

    public record MoreCopies(@Min(1) @Max(100) int quantity, @Size(max=40) String barcode) {}

    @PostMapping("/books/{id}/copies")
    @PreAuthorize("hasAuthority('book.edit')")
    @Transactional
    public Row addCopies(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody MoreCopies data) {
        db.one("select id from book where id=? for update",id);
        insertCopies(id,data.quantity,clean(data.barcode).toUpperCase(Locale.ROOT));
        db.audit(actor,"新增馆藏","书目 #" + id + "，" + data.quantity + " 册");
        return book(id);
    }

    private void insertCopies(long bookId, int quantity, String barcode) {
        if (!barcode.isEmpty()) {
            Problem.check(quantity == 1 && barcode.matches("[A-Z0-9_-]{2,40}"), "自定义馆藏码时请每次录入一册，限 2–40 位英文、数字、短横线或下划线");
            Problem.check(!barcode.matches("TS\\d+-\\d+"), "TS 加编号为系统保留格式，请换一个馆藏码");
        }
        long index = db.count("select count(*) from copy where book_id=?",bookId);
        for (int i=1; i<=quantity; i++) {
            String code = barcode.isEmpty() ? String.format(Locale.ROOT,"TS%05d-%03d",bookId,index+i) : barcode;
            db.insert("insert into copy(book_id,barcode,created_at) values(?,?,?)",bookId,code,db.now());
        }
    }

    public record CopyState(@NotBlank @Pattern(regexp="AVAILABLE|REPAIR|RETIRED") String state) {}

    @PutMapping("/copies/{id}/state")
    @PreAuthorize("hasAuthority('book.edit')")
    @Transactional
    public void state(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody CopyState data) {
        Row copy = db.one("select barcode,state from copy where id=? for update",id);
        Problem.check(!"ON_LOAN".equals(copy.str("state")),"借出中的书请先办理归还");
        db.change("update copy set state=? where id=?",data.state,id);
        db.audit(actor,"调整馆藏状态",copy.str("barcode") + " → " + data.state);
    }

    public record MemberInput(@NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{2,32}") String cardNo,
        @NotBlank @Size(max=40) String name, @Pattern(regexp="[0-9+ ()-]{0,24}") String phone,
        @Size(max=60) String village, @NotNull Boolean active, Integer rev) {}

    static final String MEMBERS = """
        select m.*,(select count(*) from loan l where l.member_id=m.id and l.returned_at is null) as borrowed,
            (select count(*) from loan l where l.member_id=m.id and l.returned_at is null and l.due_date<?) as overdue
        from member m
        """;

    @GetMapping("/members")
    @PreAuthorize("hasAuthority('member.read')")
    public Store.Page members(@RequestParam(defaultValue="") String q, @RequestParam(defaultValue="all") String state,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        String term = Store.search(q);
        String filter = switch (state) {
            case "active" -> " and m.active=true";
            case "disabled" -> " and m.active=false";
            case "all" -> "";
            default -> throw new Problem(org.springframework.http.HttpStatus.BAD_REQUEST,"未知读者状态");
        };
        return db.page(MEMBERS + """
            where (lower(m.name) like ? escape '!' or lower(m.card_no) like ? escape '!' or m.phone like ? escape '!')
            """ + filter,"m.id desc",page,size,db.today(),term,term,term);
    }

    @PostMapping("/members")
    @PreAuthorize("hasAuthority('member.edit')")
    @Transactional
    public Row addMember(@AuthenticationPrincipal Actor actor,@Valid @RequestBody MemberInput m) {
        long id = db.insert("insert into member(card_no,name,phone,village,active,joined_on) values(?,?,?,?,?,?)",
            m.cardNo.toUpperCase(Locale.ROOT),m.name.strip(),clean(m.phone),clean(m.village),m.active,db.today());
        db.audit(actor,"读者办证",m.cardNo);
        return db.one(MEMBERS+" where m.id=?",db.today(),id);
    }

    @PutMapping("/members/{id}")
    @PreAuthorize("hasAuthority('member.edit')")
    @Transactional
    public Row updateMember(@PathVariable long id,@AuthenticationPrincipal Actor actor,@Valid @RequestBody MemberInput m) {
        db.change("update member set name=?,card_no=?,phone=?,village=?,active=?,rev=rev+1 where id=? and rev=?",
            m.name.strip(),m.cardNo.toUpperCase(Locale.ROOT),clean(m.phone),clean(m.village),m.active,id,m.rev);
        if (!m.active) db.update("update app_user set auth_version=auth_version+1 where member_id=?",id);
        db.audit(actor,"编辑读者",m.cardNo);
        return db.one(MEMBERS+" where m.id=?",db.today(),id);
    }

    static String clean(String s) { return s == null ? "" : s.strip(); }
}
