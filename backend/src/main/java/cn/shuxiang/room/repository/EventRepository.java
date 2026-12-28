package cn.shuxiang.room.repository;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.event.EventRequest;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.entity.Signup;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 阅读活动与报名记录的数据库操作。 */
@Repository
public class EventRepository {
    private final Store db;

    public EventRepository(Store db) {
        this.db = db;
    }

    public static final String SELECT =
            """
select e.*,(select count(*) from signup s where s.event_id=e.id) as registered,
    (select count(*) from signup s where s.event_id=e.id and s.checked_at is not null) as attended
from reading_event e
""";

    /** 名额检查前锁定场次，直到报名或取消事务完成。 */
    public ReadingEvent lock(long id) {
        return db.entity(
                ReadingEvent.class, "select * from reading_event where id=? for update", id);
    }

    /** 按场次返回活动资料和人数。报名数统计全部记录，签到数只统计 checked_at 有值的记录。 */
    public Row detail(long id) {
        return db.one(SELECT + " where e.id=?", id);
    }

    /** 报名时锁定读者档案并检查借阅证是否启用，避免办到一半证件被停用。 */
    public boolean activeMember(long id) {
        return db.one("select active from member where id=? for update", id).flag("active");
    }

    /** 同时按活动编号和读者编号查找，防止同一人重复占用本场名额。 */
    public boolean registered(long id, long member) {
        return db.findEntity(
                        Signup.class,
                        "select * from signup where event_id=? and member_id=?",
                        id,
                        member)
                != null;
    }

    /** 统计这一场已经占用的名额。尚未签到的读者也算已报名。 */
    public long count(long id) {
        return db.count("select count(*) from signup where event_id=?", id);
    }

    /** 创建活动草稿，创建人使用当前账号编号。草稿不能直接接受报名。 */
    public long create(EventRequest e, long creatorId) {
        return db.insert(
                """
insert into reading_event(title,kind,location,host,starts_at,ends_at,capacity,description,state,creator_id)
values(?,?,?,?,?,?,?,?,'DRAFT',?)
""",
                e.title().strip(),
                e.kind().strip(),
                e.location().strip(),
                e.host().strip(),
                e.startsAt(),
                e.endsAt(),
                e.capacity(),
                Text.clean(e.description()),
                creatorId);
    }

    /** 草稿和被驳回的申请可以修改。修改后回到草稿，重新提交才能发布。 */
    public void update(long id, EventRequest e) {
        db.change(
                """
update reading_event set title=?,kind=?,location=?,host=?,starts_at=?,ends_at=?,capacity=?,
    description=?,state='DRAFT',rev=rev+1 where id=? and rev=? and state in ('DRAFT','REJECTED')
""",
                e.title().strip(),
                e.kind().strip(),
                e.location().strip(),
                e.host().strip(),
                e.startsAt(),
                e.endsAt(),
                e.capacity(),
                Text.clean(e.description()),
                id,
                e.rev());
    }

    /** 把页面看到的这个版本送审。若别人已经修改活动，版本不符时拒绝提交。 */
    public void submit(long id, int rev) {
        db.change(
                "update reading_event set state='PENDING',rev=rev+1 where id=? and rev=? and state"
                        + " in ('DRAFT','REJECTED')",
                id,
                rev);
    }

    /** 把已发布的场次标记为结束。已登记的报名、签到仍可查阅。 */
    public void finish(long id) {
        db.change(
                "update reading_event set state='FINISHED',rev=rev+1 where id=? and"
                        + " state='PUBLISHED'",
                id);
    }

    /** 只允许取消草稿、被驳回或已发布的活动。是否已有人签到由业务层先核对。 */
    public void cancel(long id) {
        db.change(
                "update reading_event set state='CANCELLED',rev=rev+1 where id=? and state in"
                        + " ('PUBLISHED','DRAFT','REJECTED')",
                id);
    }

    /** 写入活动编号、读者编号和报名时间。签到时间暂时留空，等实际到场时再填写。 */
    public long register(long id, long member) {
        return db.insert(
                "insert into signup(event_id,member_id,registered_at) values(?,?,?)",
                id,
                member,
                db.now());
    }

    /** 只删除尚未签到的报名。删除后重新统计报名人数即可得到剩余名额。 */
    public void cancelSignup(long id, long memberId) {
        db.change(
                "delete from signup where event_id=? and member_id=? and checked_at is null",
                id,
                memberId);
    }

    /** 只在原报名行上补签到时间，不增加报名人数。重复点击时不会覆盖第一次到场时间。 */
    public void checkIn(long id, long memberId, LocalDateTime now) {
        db.change(
                "update signup set checked_at=? where event_id=? and member_id=? and checked_at is"
                        + " null",
                now,
                id,
                memberId);
    }

    /** 只查可见场次。传入读者主键时进一步限定到本人已报名的活动。 */
    public Store.Page list(
            String q, String state, boolean canEdit, Long readerId, int page, int size) {
        String term = Store.search(q);
        String sql =
                SELECT
                        + """
where (lower(e.title) like ? escape '!' or lower(e.location) like ? escape '!'
or lower(e.kind) like ? escape '!')
""";
        var args = new ArrayList<Object>(List.of(term, term, term));
        if (!canEdit) sql += " and e.state in ('PUBLISHED','FINISHED','CANCELLED')";
        if (readerId != null) {
            sql += " and exists(select 1 from signup s where s.event_id=e.id and s.member_id=?)";
            args.add(readerId);
        }
        if (state.equals("upcoming")) {
            sql += " and e.state='PUBLISHED' and e.ends_at>?";
            args.add(db.now());
        } else if (!state.equals("all")) {
            sql += " and e.state=?";
            args.add(state);
        }
        String order = state.equals("upcoming") ? "e.starts_at,e.id" : "e.id desc";
        return db.page(sql, order, page, size, args.toArray());
    }

    /** 登录读者的报名状态，避免向读者返回其他人的名单。 */
    public List<Row> forReader(long memberId) {
        return db.rows("select event_id,checked_at from signup where member_id=?", memberId);
    }

    /** 按活动编号联查报名人，供现场签到和导出使用。 */
    public List<Row> signups(long id) {
        return db.rows(
                """
                select s.id,s.member_id,m.name,m.card_no,s.registered_at,s.checked_at
                from signup s join member m on m.id=s.member_id where s.event_id=? order by s.id
                """,
                id);
    }

    /** 只统计已经实际到场的读者。 */
    public long attendedCount(long id) {
        return db.count(
                "select count(*) from signup where event_id=? and checked_at is not null", id);
    }
}
