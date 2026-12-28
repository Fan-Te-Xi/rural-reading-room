package cn.shuxiang.room.repository;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.catalog.BookRequest;
import cn.shuxiang.room.dto.catalog.MemberRequest;
import cn.shuxiang.room.entity.Book;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.exception.Problem;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;

/** 书目、复本与读者的数据库操作。 */
@Repository
public class CatalogRepository {
    private final Store db;

    public CatalogRepository(Store db) {
        this.db = db;
    }

    static final String BOOKS =
            """
select b.*,coalesce(inventory.total,0) as total,coalesce(inventory.available,0) as available,
    coalesce(inventory.on_loan,0) as on_loan from book b
left join (select book_id,count(*) as total,
    sum(case when state='AVAILABLE' then 1 else 0 end) as available,
    sum(case when state='ON_LOAN' then 1 else 0 end) as on_loan
    from copy where state<>'RETIRED' group by book_id) inventory on inventory.book_id=b.id
""";

    /** 按关键词、类别和可借条件分页检索。先按书目汇总复本，再返回数量，避免把同名的每一册都列为书目。 */
    public Store.Page books(String q, String category, boolean available, int page, int size) {
        String term = Store.search(q);
        String select =
                BOOKS
                        + """
where (lower(b.title) like ? escape '!' or lower(b.author) like ? escape '!'
   or lower(b.isbn) like ? escape '!' or exists
      (select 1 from copy c where c.book_id=b.id and lower(c.barcode) like ? escape '!'))
   and (?='' or b.category=?) and (?=false or inventory.available>0)
""";
        return db.page(
                select,
                "b.id desc",
                page,
                size,
                term,
                term,
                term,
                term,
                category,
                category,
                available);
    }

    /** 从已有书目中提取类别，供列表筛选和录入时选择。 */
    public List<String> categories() {
        return db.rows("select distinct category from book order by category").stream()
                .map(r -> r.str("category"))
                .toList();
    }

    /** 按书目编号返回详情和各册馆藏码，借出弹窗据此选择具体实物。 */
    public Row book(long id) {
        Row book = db.one(BOOKS + " where b.id=?", id);
        book.put(
                "copies",
                db.rows(
                        "select id,barcode,state,created_at from copy where book_id=? order by id",
                        id));
        return book;
    }

    static final String MEMBERS =
            """
select m.*,(select count(*) from loan l where l.member_id=m.id and l.returned_at is null) as borrowed,
    (select count(*) from loan l where l.member_id=m.id and l.returned_at is null and l.due_date<?) as overdue
from member m
""";

    /** 分页查找读者并统计未还和逾期册数，供档案列表和借书弹窗判断可借资格。 */
    public Store.Page members(String q, String state, int page, int size) {
        String term = Store.search(q);
        String filter =
                switch (state) {
                    case "active" -> " and m.active=true";
                    case "disabled" -> " and m.active=false";
                    case "all" -> "";
                    default ->
                            throw new Problem(
                                    org.springframework.http.HttpStatus.BAD_REQUEST, "未知读者状态");
                };
        return db.page(
                MEMBERS
                        + """
where (lower(m.name) like ? escape '!' or lower(m.card_no) like ? escape '!' or m.phone like ? escape '!')
"""
                        + filter,
                "m.id desc",
                page,
                size,
                db.today(),
                term,
                term,
                term);
    }

    /** 按读者主键联查未还和逾期数量。办理借阅前，页面据此提前提示限制。 */
    public Row member(long id) {
        return db.one(MEMBERS + " where m.id=?", db.today(), id);
    }

    /** 增补馆藏时先锁书目。两个窗口给同一种书加册时，需要依次计算下一张条码。 */
    public Book lockBook(long id) {
        return db.entity(Book.class, "select * from book where id=? for update", id);
    }

    /** 按实物主键锁定这一册，再判断馆员是否可以把它改为维修或注销状态。 */
    public Copy lockCopy(long id) {
        return db.entity(Copy.class, "select * from copy where id=? for update", id);
    }

    /** 计算这个书目曾登记过的总册数，包括已注销的册。生成新条码时不能复用旧编号。 */
    public long copyCount(long bookId) {
        return db.count("select count(*) from copy where book_id=?", bookId);
    }

    /** 修改一册的在架、维修或注销状态。调用前由 CatalogService 排除仍在借的书。 */
    public void updateState(long id, String state) {
        db.change("update copy set state=? where id=?", state, id);
    }

    /** 新建书目并返回数据库分配的 book.id。接下来每册入库都把这个值写入 copy.book_id。 */
    public long createBook(BookRequest input) {
        return db.insert(
                """
insert into book(title,author,isbn,publisher,category,shelf,created_at) values(?,?,?,?,?,?,?)
""",
                input.title().strip(),
                input.author().strip(),
                input.normalizedIsbn(),
                Text.clean(input.publisher()),
                input.category().strip(),
                input.shelf().strip(),
                db.now());
    }

    /** 只有版本号 rev 仍与页面一致时才更新书目。更新后版本加一，旧页面再次保存会收到冲突提示。 */
    public void updateBook(long id, BookRequest input) {
        db.change(
                """
update book set title=?,author=?,isbn=?,publisher=?,category=?,shelf=?,rev=rev+1 where id=? and rev=?
""",
                input.title().strip(),
                input.author().strip(),
                input.normalizedIsbn(),
                Text.clean(input.publisher()),
                input.category().strip(),
                input.shelf().strip(),
                id,
                input.rev());
    }

    /** 登记一册实物。多册书可以共用 bookId，馆藏码 code 必须各不相同。 */
    public long insertCopy(long bookId, String code) {
        return db.insert(
                "insert into copy(book_id,barcode,created_at) values(?,?,?)",
                bookId,
                code,
                db.now());
    }

    /** 新增读者并记录办证日期。card_no 统一转为大写，后续凭证号办理借书。 */
    public long createMember(MemberRequest m) {
        return db.insert(
                "insert into member(card_no,name,phone,village,active,joined_on)"
                        + " values(?,?,?,?,?,?)",
                m.cardNo().toUpperCase(Locale.ROOT),
                m.name().strip(),
                Text.clean(m.phone()),
                Text.clean(m.village()),
                m.active(),
                db.today());
    }

    /** 按主键和版本修改读者资料。即使换了证号，原借单也能通过 member_id 找到这个人。 */
    public void updateMember(long id, MemberRequest m) {
        db.change(
                "update member set name=?,card_no=?,phone=?,village=?,active=?,rev=rev+1 where id=?"
                        + " and rev=?",
                m.name().strip(),
                m.cardNo().toUpperCase(Locale.ROOT),
                Text.clean(m.phone()),
                Text.clean(m.village()),
                m.active(),
                id,
                m.rev());
    }

    /** 停用借阅证时同步作废关联账号的旧会话。 */
    public void invalidateSessions(long memberId) {
        db.update("update app_user set auth_version=auth_version+1 where member_id=?", memberId);
    }
}
