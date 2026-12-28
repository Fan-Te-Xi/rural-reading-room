package cn.shuxiang.room.repository;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.exception.Problem;

import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code @Repository} 标记负责读写数据库的类。查单张表时把一行装入实体，台账需要多张表的信息，所以返回组合后的 Row。
 */
@Repository
public class LoanRepository {
    private final Store db;

    public LoanRepository(Store db) {
        this.db = db;
    }

    // 先判断实际归还时间，再判断应还日。逾期是查询时计算的状态，跨天后无需定时更新全表。
    public static final String SELECT =
            """
            select l.id,l.copy_id,l.member_id,l.borrowed_at,l.due_date,l.renewed,l.returned_at,
                c.barcode,b.id as book_id,b.title,b.author,b.category,b.shelf,m.card_no,m.name,
                case when l.returned_at is not null then 'RETURNED'
                when l.due_date<? then 'OVERDUE' else 'BORROWED' end as state
            from loan l join copy c on c.id=l.copy_id join book b on b.id=c.book_id
                join member m on m.id=l.member_id
            """;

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
    public Store.Page loans(String q, String state, Long memberId, int page, int size) {
        Filter f = filter(q, state, memberId);
        return db.page(
                f.sql,
                "overdue".equals(state) ? "l.due_date,l.id" : "l.borrowed_at desc,l.id desc",
                page,
                size,
                f.args);
    }

    /** 与列表共用检索条件，多读一行让业务层判断是否超过导出上限。 */
    public List<Row> exportRows(String q, String state, Long memberId) {
        Filter f = filter(q, state, memberId);
        return db.rows(f.sql + " order by l.borrowed_at desc,l.id desc limit 10001", f.args);
    }

    /** 只从数据库读取当前书屋的借期、上限和逾期策略。 */
    public RoomSettings settings() {
        return db.entity(RoomSettings.class, "select * from room_settings where id=1");
    }

    /** FOR UPDATE 让同样要锁这条记录的请求等待，直到当前事务提交或回滚。证号不存在时返回 null，由业务层给出提示。 */
    public Member lockMember(String cardNo) {
        return db.findEntity(
                Member.class, "select * from member where card_no=? for update", cardNo);
    }

    /** 按唯一条码锁定并读取这一册书。条码通过问号传入，避免把用户输入拼进 SQL。 */
    public Copy lockCopy(String barcode) {
        return db.findEntity(Copy.class, "select * from copy where barcode=? for update", barcode);
    }

    /** 续借和归还互斥。 */
    public Loan lockLoan(long id) {
        return db.entity(Loan.class, "select * from loan where id=? for update", id);
    }

    /** 续借前重新读取借阅证状态，防止停用后继续延长借期。 */
    public boolean activeMember(long id) {
        return db.one("select active from member where id=?", id).flag("active");
    }

    /** 只数还没有归还时间的借单。一个人历史上借过 20 册、还了 18 册，当前在借就是 2 册。 */
    public long activeCount(long memberId) {
        return db.count(
                "select count(*) from loan where member_id=? and returned_at is null", memberId);
    }

    /** 同时满足未归还和应还日早于今天，才算逾期。今天到期的书仍能按时归还。 */
    public boolean hasOverdue(long memberId) {
        return db.count(
                        "select count(*) from loan where member_id=? and returned_at is null and"
                                + " due_date<?",
                        memberId,
                        db.today())
                > 0;
    }

    /** 借出和归还都检查原状态，更新行数不等于一时抛出冲突并回滚。 */
    public void lendCopy(long id) {
        db.change("update copy set state='ON_LOAN' where id=? and state='AVAILABLE'", id);
    }

    /** 归还后把这册书从在借改回在架。若它已经是别的状态，change 会抛出异常，让整笔归还回滚。 */
    public void releaseCopy(long id) {
        db.change("update copy set state='AVAILABLE' where id=? and state='ON_LOAN'", id);
    }

    /** 这里有六个问号。第一个和最后一个都填复本号。copy_id 永久记录借的是哪一册，open_copy_id 仅在未归还时占用。唯一约束阻止同一册出现两笔在借记录。 */
    public long insert(long copyId, long memberId, LocalDate dueDate, long actorId) {
        return db.insert(
                """
insert into loan(copy_id,member_id,borrowed_at,due_date,issued_by,open_copy_id)
values(?,?,?,?,?,?)
""",
                copyId,
                memberId,
                db.now(),
                dueDate,
                actorId,
                copyId);
    }

    /** 归还保留 copy_id，只清空唯一占用键 open_copy_id。 */
    public void close(long id, long actorId) {
        db.change(
                "update loan set returned_at=?,received_by=?,open_copy_id=null where id=? and"
                        + " returned_at is null",
                db.now(),
                actorId,
                id);
    }

    /** 用页面上的旧次数拦截重复续借。两个窗口都提交 0 时，第一次改成 1，第二次的 WHERE 条件就匹配不到记录。 */
    public void extend(long id, int renewed, LocalDate dueDate) {
        db.change(
                "update loan set due_date=?,renewed=renewed+1 where id=? and renewed=?",
                dueDate,
                id,
                renewed);
    }

    /** 页面需要书名、条码和证号，使用多表投影而非直接暴露持久化实体。 */
    public Row detail(long id) {
        return db.one(SELECT + " where l.id=?", db.today(), id);
    }
}
