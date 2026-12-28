package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.DashboardMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.DashboardService;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/** 工作台统计与待办汇总。由 DashboardController 传入已校验的参数。 */
@Service
public class DashboardServiceImpl implements DashboardService {
    private final RoomSupport db;
    private final DashboardMapper mapper;

    public DashboardServiceImpl(DashboardMapper mapper, RoomSupport db) {
        this.mapper = mapper;
        this.db = db;
    }

    /** 统计当前用户可办理的待审批事项和可见的逾期记录。读者只看到本人的逾期数。 */
    @Override
    public Map<String, Long> inbox(Actor actor) {
        long tasks = actor.can("flow.review") ? mapper.pending(actor.roleCode(), actor.id()) : 0;
        long overdue =
                actor.can("loan.read")
                        ? mapper.overdue(db.today())
                        : actor.can("self")
                                ? mapper.readerOverdue(db.today(), actor.readerId())
                                : 0;
        return Map.of("tasks", tasks, "overdue", overdue);
    }

    /** 汇总馆藏、借阅、读者、活动与热门书目。days 只接受 7、14、30，借阅提醒另行检查权限。 */
    @Override
    public Map<String, Object> dashboard(Actor actor, int days) {
        Problem.check(Set.of(7, 14, 30).contains(days), "请选择 7、14 或 30 天");
        LocalDate today = db.today();
        var month = today.withDayOfMonth(1);
        var data = new LinkedHashMap<String, Object>();
        data.put("today", today);
        data.put("copies", mapper.copies());
        data.put("titles", mapper.titles());
        data.put("available", mapper.available());
        data.put("loans", mapper.activeLoans());
        data.put("borrowedToday", mapper.borrowedSince(today.atStartOfDay()));
        data.put("returnedToday", mapper.returnedSince(today.atStartOfDay()));
        data.put("dueToday", mapper.due(today));
        data.put("overdue", mapper.overdue(today));
        data.put("members", mapper.readers());
        data.put("joinedMonth", mapper.joined(month));
        data.put(
                "events",
                mapper.monthlyEvents(month.atStartOfDay(), month.plusMonths(1).atStartOfDay()));
        data.put("upcoming", mapper.upcoming(db.now()));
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
