package cn.shuxiang.room.repository;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.event.EventRequest;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.entity.Signup;

import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.*;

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

    public Row detail(long id) {
        return db.one(SELECT + " where e.id=?", id);
    }

    public boolean activeMember(long id) {
        return db.one("select active from member where id=? for update", id).flag("active");
    }

    public boolean registered(long id, long member) {
        return db.findEntity(
                        Signup.class,
                        "select * from signup where event_id=? and member_id=?",
                        id,
                        member)
                != null;
    }

    public long count(long id) {
        return db.count("select count(*) from signup where event_id=?", id);
    }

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

    public void submit(long id, int rev) {
        db.change(
                "update reading_event set state='PENDING',rev=rev+1 where id=? and rev=? and state"
                        + " in ('DRAFT','REJECTED')",
                id,
                rev);
    }

    public void finish(long id) {
        db.change(
                "update reading_event set state='FINISHED',rev=rev+1 where id=? and"
                        + " state='PUBLISHED'",
                id);
    }

    public void cancel(long id) {
        db.change(
                "update reading_event set state='CANCELLED',rev=rev+1 where id=? and state in"
                        + " ('PUBLISHED','DRAFT','REJECTED')",
                id);
    }

    public long register(long id, long member) {
        return db.insert(
                "insert into signup(event_id,member_id,registered_at) values(?,?,?)",
                id,
                member,
                db.now());
    }

    public void cancelSignup(long id, long memberId) {
        db.change(
                "delete from signup where event_id=? and member_id=? and checked_at is null",
                id,
                memberId);
    }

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
