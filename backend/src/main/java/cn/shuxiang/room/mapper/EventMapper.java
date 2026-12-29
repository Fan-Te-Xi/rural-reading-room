package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.entity.Signup;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** EventService 对应的数据访问入口。 */
@Repository
public class EventMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public EventMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 按用户权限、报名情况和时间筛选活动，未发布的草稿只对编辑人员可见。 */
    public Page<Row> events(
            Page<Row> page,
            String term,
            String state,
            boolean canEdit,
            Long readerId,
            LocalDateTime now) {
        var query =
                Wrappers.<ReadingEvent>query()
                        .apply(
                                "(lower(e.title) like {0} escape '!' or lower(e.location) like {0}"
                                        + " escape '!' or lower(e.kind) like {0} escape '!')",
                                term)
                        .in(!canEdit, "e.state", "PUBLISHED", "FINISHED", "CANCELLED")
                        .exists(
                                readerId != null,
                                "select 1 from signup s where s.event_id=e.id and s.member_id={0}",
                                readerId);
        if ("upcoming".equals(state))
            query.eq("e.state", "PUBLISHED").gt("e.ends_at", now).orderByAsc("e.starts_at", "e.id");
        else query.eq(!"all".equals(state), "e.state", state).orderByDesc("e.id");
        page.setRecords(sql.rows("EventMapper.withAttendance", page, query, Map.of()));
        return page;
    }

    /** 读者端只查自己的报名。 */
    public List<Signup> forReader(long memberId) {
        return sql.selectList(
                Signup.class,
                Wrappers.<Signup>lambdaQuery()
                        .select(Signup::getEventId, Signup::getCheckedAt)
                        .eq(Signup::getMemberId, memberId));
    }

    /** 新增阅读活动。 */
    public int insertReadingEvent(ReadingEvent item) {
        return sql.insert(item);
    }

    /** 阅读活动详情包含报名人数和已签到人数。 */
    public Row detail(long id) {
        return sql
                .rows(
                        "EventMapper.withAttendance",
                        null,
                        Wrappers.<ReadingEvent>query().eq("e.id", id),
                        Map.of())
                .stream()
                .findFirst()
                .orElse(null);
    }

    /** 修改被驳回的申请后，回到草稿等待重新提交。 */
    public int edit(ReadingEvent event) {
        return sql.update(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getTitle, event.getTitle())
                        .set(ReadingEvent::getKind, event.getKind())
                        .set(ReadingEvent::getLocation, event.getLocation())
                        .set(ReadingEvent::getHost, event.getHost())
                        .set(ReadingEvent::getStartsAt, event.getStartsAt())
                        .set(ReadingEvent::getEndsAt, event.getEndsAt())
                        .set(ReadingEvent::getCapacity, event.getCapacity())
                        .set(ReadingEvent::getDescription, event.getDescription())
                        .set(ReadingEvent::getState, "DRAFT")
                        .in(ReadingEvent::getState, "DRAFT", "REJECTED")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, event.getId())
                        .eq(ReadingEvent::getRev, event.getRev()));
    }

    /** 先锁活动，再检查剩余名额。 */
    public ReadingEvent lock(long id) {
        return sql.selectOne(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaQuery()
                        .eq(ReadingEvent::getId, id)
                        .last("FOR UPDATE"));
    }

    /** 旧版本不能送审。 */
    public int submit(long id, int rev) {
        return sql.update(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, "PENDING")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, id)
                        .eq(ReadingEvent::getRev, rev)
                        .in(ReadingEvent::getState, "DRAFT", "REJECTED"));
    }

    /** 判断是否已有到场读者。 */
    public long attendedCount(long id) {
        return sql.selectCount(
                Signup.class,
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .isNotNull(Signup::getCheckedAt));
    }

    /** 取消前由服务层检查是否已有签到记录。 */
    public int cancel(long id) {
        return sql.update(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, "CANCELLED")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, id)
                        .in(ReadingEvent::getState, "PUBLISHED", "DRAFT", "REJECTED"));
    }

    /** 结束场次后依然保留名单。 */
    public int finish(long id) {
        return sql.update(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, "FINISHED")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, id)
                        .eq(ReadingEvent::getState, "PUBLISHED"));
    }

    /** 按报名先后顺序查询指定活动的读者名单。 */
    public List<Row> signups(long id) {
        return sql.rows(
                "EventMapper.withReader",
                null,
                Wrappers.<Signup>query().eq("s.event_id", id).orderByAsc("s.id"),
                Map.of());
    }

    /** 报名时锁定借阅证，避免同时停用。 */
    public Boolean lockActive(long id) {
        Member reader =
                sql.selectOne(
                        Member.class,
                        Wrappers.<Member>lambdaQuery()
                                .select(Member::getActive)
                                .eq(Member::getId, id)
                                .last("FOR UPDATE"));
        return reader == null ? null : reader.getActive();
    }

    /** 检查读者是否已报名。 */
    public boolean alreadyRegistered(long id, long member) {
        return sql.exists(
                Signup.class,
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, member));
    }

    /** 统计活动报名人数。 */
    public long signupCount(long id) {
        return sql.selectCount(
                Signup.class, Wrappers.<Signup>lambdaQuery().eq(Signup::getEventId, id));
    }

    /** 新增报名记录。 */
    public int insertSignup(Signup item) {
        return sql.insert(item);
    }

    /** 只撤销未签到的报名。 */
    public int cancelSignup(long id, long memberId) {
        return sql.delete(
                Signup.class,
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, memberId)
                        .isNull(Signup::getCheckedAt));
    }

    /** 重复点击时不能覆盖首次签到时间。 */
    public int checkIn(long id, long memberId, LocalDateTime now) {
        return sql.update(
                Signup.class,
                Wrappers.<Signup>lambdaUpdate()
                        .set(Signup::getCheckedAt, now)
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, memberId)
                        .isNull(Signup::getCheckedAt));
    }
}
