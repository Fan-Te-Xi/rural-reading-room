package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Book;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.security.Actor;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;
import java.util.Map;

/** DashboardService 对应的数据访问入口。 */
@Repository
public class DashboardMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public DashboardMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 统计当前用户可办理的审批任务。 */
    public long pending(Actor actor) {
        return sql.selectCount(
                FlowInstance.class,
                Wrappers.<FlowInstance>lambdaQuery()
                        .eq(FlowInstance::getState, "PENDING")
                        .eq(FlowInstance::getAssignedRole, actor.roleCode())
                        .and(
                                q ->
                                        q.ne(FlowInstance::getInitiatorId, actor.id())
                                                .or()
                                                .eq(FlowInstance::getAllowSelf, true)));
    }

    /** 应还日当天仍能按时归还。 */
    public long overdueCount(long memberId, LocalDate today) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery()
                        .eq(Loan::getMemberId, memberId)
                        .isNull(Loan::getReturnedAt)
                        .lt(Loan::getDueDate, today));
    }

    /** 统计逾期未还数量。 */
    public long overdue(LocalDate today) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery()
                        .isNull(Loan::getReturnedAt)
                        .lt(Loan::getDueDate, today));
    }

    /** 统计未注销的馆藏册数。 */
    public long copies() {
        return sql.selectCount(
                Copy.class, Wrappers.<Copy>lambdaQuery().ne(Copy::getState, "RETIRED"));
    }

    /** 统计书目数量。 */
    public long titles() {
        return sql.selectCount(Book.class, null);
    }

    /** 统计在架册数。 */
    public long available() {
        return sql.selectCount(
                Copy.class, Wrappers.<Copy>lambdaQuery().eq(Copy::getState, "AVAILABLE"));
    }

    /** 统计未还借阅单。 */
    public long activeLoans() {
        return sql.selectCount(
                Loan.class, Wrappers.<Loan>lambdaQuery().isNull(Loan::getReturnedAt));
    }

    /** 统计今日借出数量。 */
    public long borrowedToday(LocalDate today) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery().ge(Loan::getBorrowedAt, today.atStartOfDay()));
    }

    /** 统计今日归还数量。 */
    public long returnedToday(LocalDate today) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery().ge(Loan::getReturnedAt, today.atStartOfDay()));
    }

    /** 统计今日应还数量。 */
    public long dueToday(LocalDate today) {
        return sql.selectCount(
                Loan.class,
                Wrappers.<Loan>lambdaQuery()
                        .isNull(Loan::getReturnedAt)
                        .eq(Loan::getDueDate, today));
    }

    /** 统计有效读者人数。 */
    public long activeMembers() {
        return sql.selectCount(
                Member.class, Wrappers.<Member>lambdaQuery().eq(Member::getActive, true));
    }

    /** 统计本月新增读者。 */
    public long joined(LocalDate month) {
        return sql.selectCount(
                Member.class,
                Wrappers.<Member>lambdaQuery()
                        .eq(Member::getActive, true)
                        .ge(Member::getJoinedOn, month));
    }

    /** 统计本月公开活动。 */
    public long monthlyEvents(LocalDate month) {
        return sql.selectCount(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaQuery()
                        .in(ReadingEvent::getState, "PUBLISHED", "FINISHED")
                        .ge(ReadingEvent::getStartsAt, month.atStartOfDay())
                        .lt(ReadingEvent::getStartsAt, month.plusMonths(1).atStartOfDay()));
    }

    /** 统计未结束的已发布活动。 */
    public long upcoming(LocalDateTime now) {
        return sql.selectCount(
                ReadingEvent.class,
                Wrappers.<ReadingEvent>lambdaQuery()
                        .eq(ReadingEvent::getState, "PUBLISHED")
                        .gt(ReadingEvent::getEndsAt, now));
    }

    /** 工作台显示最近四场已发布且尚未结束的活动。 */
    public List<Row> agenda(LocalDateTime now) {
        return sql.rows(
                "EventMapper.withAttendance",
                null,
                Wrappers.<ReadingEvent>query()
                        .eq("e.state", "PUBLISHED")
                        .gt("e.ends_at", now)
                        .orderByAsc("e.starts_at", "e.id")
                        .last("LIMIT 4"),
                Map.of());
    }

    /** 按借出次数取指定日期以来最热门的五种书。 */
    public List<Row> popular(LocalDateTime start) {
        return sql.rows(
                "CatalogMapper.borrowRanking",
                null,
                Wrappers.<Book>query()
                        .ge("l.borrowed_at", start)
                        .groupBy("b.id", "b.title", "b.category", "b.author")
                        .orderByDesc("times")
                        .orderByAsc("b.id")
                        .last("LIMIT 5"),
                Map.of());
    }

    /** 取最早需要归还的五张未还借阅单。 */
    public List<Row> reminders(LocalDate today, LocalDate until) {
        return sql.rows(
                "LoanMapper.withDetails",
                null,
                Wrappers.<Loan>query()
                        .isNull("l.returned_at")
                        .le("l.due_date", until)
                        .orderByAsc("l.due_date", "l.id")
                        .last("LIMIT 5"),
                Map.of("today", today));
    }

    /** 按日期汇总借出或归还册数，统计区间包含开始时间，不包含结束时间。 */
    public List<Row> dailyTrend(boolean borrowed, LocalDateTime start, LocalDateTime end) {
        String column = borrowed ? "borrowed_at" : "returned_at";
        String day = borrowed ? "CAST(borrowed_at AS DATE)" : "CAST(returned_at AS DATE)";
        var query =
                Wrappers.<Loan>query()
                        .select(day + " AS day_key", "COUNT(*) AS total")
                        .ge(column, start)
                        .lt(column, end)
                        .groupBy(day);
        return sql.selectRows(Loan.class, null, query);
    }
}
