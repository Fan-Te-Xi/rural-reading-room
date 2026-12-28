package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.BookMapper;
import cn.shuxiang.room.mapper.CopyMapper;
import cn.shuxiang.room.mapper.DashboardMapper;
import cn.shuxiang.room.mapper.FlowEngineMapper;
import cn.shuxiang.room.mapper.LoanMapper;
import cn.shuxiang.room.mapper.MemberMapper;
import cn.shuxiang.room.mapper.ReadingEventMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.DashboardService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/** 工作台统计与待办汇总。由 DashboardController 传入已校验的参数。 */
@Service
public class DashboardServiceImpl implements DashboardService {
    /** 统计借出、归还、到期和逾期的借阅单。 */
    private final LoanMapper loans;

    /** 统计书屋收录的书目数量。 */
    private final BookMapper books;

    /** 统计馆藏总册数和在架册数。 */
    private final CopyMapper copies;

    /** 统计本月活动和即将举办或正在进行的活动。 */
    private final ReadingEventMapper events;

    /** 统计有效读者和本月新增读者。 */
    private final MemberMapper members;

    /** 统计当前用户可以审批的待办任务。 */
    private final FlowEngineMapper flows;

    /** 按书屋当地时间确定统计日期和时间范围。 */
    private final RoomSupport db;

    /** 查询近期活动、热门图书、借阅趋势和还书提醒。 */
    private final DashboardMapper mapper;

    public DashboardServiceImpl(
            LoanMapper loans,
            BookMapper books,
            CopyMapper copies,
            ReadingEventMapper events,
            MemberMapper members,
            FlowEngineMapper flows,
            DashboardMapper mapper,
            RoomSupport db) {
        this.loans = loans;
        this.books = books;
        this.copies = copies;
        this.events = events;
        this.members = members;
        this.flows = flows;

        this.mapper = mapper;
        this.db = db;
    }

    /** 统计当前用户可办理的待审批事项和可见的逾期记录。读者只看到本人的逾期数。 */
    @Override
    public Map<String, Long> inbox(Actor actor) {
        long tasks =
                actor.can("flow.review")
                        ? flows.selectCount(
                                Wrappers.<FlowInstance>lambdaQuery()
                                        .eq(FlowInstance::getState, "PENDING")
                                        .eq(FlowInstance::getAssignedRole, actor.roleCode())
                                        .and(
                                                q ->
                                                        q.ne(
                                                                        FlowInstance
                                                                                ::getInitiatorId,
                                                                        actor.id())
                                                                .or()
                                                                .eq(
                                                                        FlowInstance::getAllowSelf,
                                                                        true)))
                        : 0;
        long overdue =
                actor.can("loan.read")
                        ? overdue(db.today())
                        : actor.can("self") ? loans.overdueCount(actor.readerId(), db.today()) : 0;
        return Map.of("tasks", tasks, "overdue", overdue);
    }

    /** 未还且已经超过应还日的借单才计入全馆逾期数。 */
    private long overdue(LocalDate today) {
        return loans.selectCount(
                Wrappers.<Loan>lambdaQuery()
                        .isNull(Loan::getReturnedAt)
                        .lt(Loan::getDueDate, today));
    }

    /** 汇总馆藏、借阅、读者、活动与热门书目。days 只接受 7、14、30，借阅提醒另行检查权限。 */
    @Override
    public Map<String, Object> dashboard(Actor actor, int days) {
        Problem.check(Set.of(7, 14, 30).contains(days), "请选择 7、14 或 30 天");
        LocalDate today = db.today();
        var month = today.withDayOfMonth(1);
        var data = new LinkedHashMap<String, Object>();
        data.put("today", today);
        data.put(
                "copies",
                copies.selectCount(Wrappers.<Copy>lambdaQuery().ne(Copy::getState, "RETIRED")));
        data.put("titles", books.selectCount(null));
        data.put(
                "available",
                copies.selectCount(Wrappers.<Copy>lambdaQuery().eq(Copy::getState, "AVAILABLE")));
        data.put(
                "loans",
                loans.selectCount(Wrappers.<Loan>lambdaQuery().isNull(Loan::getReturnedAt)));
        data.put(
                "borrowedToday",
                loans.selectCount(
                        Wrappers.<Loan>lambdaQuery()
                                .ge(Loan::getBorrowedAt, today.atStartOfDay())));
        data.put(
                "returnedToday",
                loans.selectCount(
                        Wrappers.<Loan>lambdaQuery()
                                .ge(Loan::getReturnedAt, today.atStartOfDay())));
        data.put(
                "dueToday",
                loans.selectCount(
                        Wrappers.<Loan>lambdaQuery()
                                .isNull(Loan::getReturnedAt)
                                .eq(Loan::getDueDate, today)));
        data.put("overdue", overdue(today));
        data.put(
                "members",
                members.selectCount(Wrappers.<Member>lambdaQuery().eq(Member::getActive, true)));
        data.put(
                "joinedMonth",
                members.selectCount(
                        Wrappers.<Member>lambdaQuery()
                                .eq(Member::getActive, true)
                                .ge(Member::getJoinedOn, month)));
        data.put(
                "events",
                events.selectCount(
                        Wrappers.<ReadingEvent>lambdaQuery()
                                .in(ReadingEvent::getState, "PUBLISHED", "FINISHED")
                                .ge(ReadingEvent::getStartsAt, month.atStartOfDay())
                                .lt(
                                        ReadingEvent::getStartsAt,
                                        month.plusMonths(1).atStartOfDay())));
        data.put(
                "upcoming",
                events.selectCount(
                        Wrappers.<ReadingEvent>lambdaQuery()
                                .eq(ReadingEvent::getState, "PUBLISHED")
                                .gt(ReadingEvent::getEndsAt, db.now())));
        data.put("agenda", mapper.agenda(db.now()));
        data.put("trend", trend(today, days));
        data.put("popular", mapper.popular(today.minusDays(29).atStartOfDay()));
        if (actor.can("loan.read"))
            data.put("reminders", mapper.reminders(today, today.plusDays(3)));
        return data;
    }

    /** 先把每天的借出和归还数填为零，再按日期覆盖。时间范围含起始日，不含结束日的次日零点。 */
    private List<Map<String, Object>> trend(LocalDate today, int days) {
        LocalDate start = today.minusDays(days - 1);
        var stats = new LinkedHashMap<LocalDate, Map<String, Object>>();
        for (int i = 0; i < days; i++) {
            LocalDate d = start.plusDays(i);
            var values = new LinkedHashMap<String, Object>();
            values.put("date", d);
            values.put("borrowed", 0);
            values.put("returned", 0);
            stats.put(d, values);
        }
        // 借出和归还分别按日期汇总，没有记录的日期保留零。
        for (String column : List.of("borrowed_at", "returned_at")) {
            for (var r :
                    (column.startsWith("b")
                            ? mapper.borrowedTrend(
                                    start.atStartOfDay(), today.plusDays(1).atStartOfDay())
                            : mapper.returnedTrend(
                                    start.atStartOfDay(), today.plusDays(1).atStartOfDay()))) {
                stats.get(r.date("dayKey"))
                        .put(column.startsWith("b") ? "borrowed" : "returned", r.num("total"));
            }
        }
        return new ArrayList<>(stats.values());
    }
}
