package cn.shuxiang.room;

import java.time.LocalDate;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final Store db;
    public DashboardController(Store db) { this.db=db; }

    @GetMapping("/inbox")
    public Map<String,Long> inbox(@AuthenticationPrincipal Actor actor) {
        long tasks = actor.can("flow.review") ? db.count("""
            select count(*) from flow_instance where state='PENDING' and assigned_role=?
                and (initiator_id<>? or allow_self=true)
            """,actor.roleCode(),actor.id()) : 0;
        long overdue = actor.can("loan.read")
            ? db.count("select count(*) from loan where returned_at is null and due_date<?",db.today())
            : actor.can("self") ? db.count("select count(*) from loan where returned_at is null and due_date<? and member_id=?",
                db.today(),actor.readerId()) : 0;
        return Map.of("tasks",tasks,"overdue",overdue);
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('board')")
    public Map<String,Object> dashboard(@AuthenticationPrincipal Actor actor,@RequestParam(defaultValue="7") int days) {
        Problem.check(Set.of(7,14,30).contains(days),"请选择 7、14 或 30 天");
        LocalDate today=db.today();
        var month=today.withDayOfMonth(1);
        var data=new LinkedHashMap<String,Object>();
        data.put("today",today);
        data.put("copies",db.count("select count(*) from copy where state<>'RETIRED'"));
        data.put("titles",db.count("select count(*) from book"));
        data.put("available",db.count("select count(*) from copy where state='AVAILABLE'"));
        data.put("loans",db.count("select count(*) from loan where returned_at is null"));
        data.put("borrowedToday",db.count("select count(*) from loan where borrowed_at>=?",today.atStartOfDay()));
        data.put("returnedToday",db.count("select count(*) from loan where returned_at>=?",today.atStartOfDay()));
        data.put("dueToday",db.count("select count(*) from loan where returned_at is null and due_date=?",today));
        data.put("overdue",db.count("select count(*) from loan where returned_at is null and due_date<?",today));
        data.put("members",db.count("select count(*) from member where active=true"));
        data.put("joinedMonth",db.count("select count(*) from member where joined_on>=? and active=true",month));
        data.put("events",db.count("""
            select count(*) from reading_event where state in ('PUBLISHED','FINISHED') and starts_at>=? and starts_at<?
            """,month.atStartOfDay(),month.plusMonths(1).atStartOfDay()));
        data.put("upcoming",db.count("select count(*) from reading_event where state='PUBLISHED' and ends_at>?",db.now()));
        data.put("agenda",db.rows(EventController.SELECT+
            " where e.state='PUBLISHED' and e.ends_at>? order by e.starts_at,e.id limit 4",db.now()));
        data.put("trend",trend(today,days));
        data.put("popular",db.rows("""
            select b.id,b.title,b.category,b.author,count(*) as times
            from loan l join copy c on c.id=l.copy_id join book b on b.id=c.book_id
            where l.borrowed_at>=? group by b.id,b.title,b.category,b.author
            order by times desc,b.id limit 5
            """,today.minusDays(29).atStartOfDay()));
        if (actor.can("loan.read")) data.put("reminders",db.rows(LoanController.SELECT+
            " where l.returned_at is null and l.due_date<=? order by l.due_date,l.id limit 5",today,today.plusDays(3)));
        return data;
    }

    private List<Map<String,Object>> trend(LocalDate today,int days) {
        LocalDate start=today.minusDays(days-1);
        var stats=new LinkedHashMap<LocalDate,Map<String,Object>>();
        for (int i=0;i<days;i++) {
            LocalDate d=start.plusDays(i);
            var values = new LinkedHashMap<String,Object>();
            values.put("date",d);
            values.put("borrowed",0);
            values.put("returned",0);
            stats.put(d,values);
        }
        for (String column:List.of("borrowed_at","returned_at")) {
            for (var r: db.rows("select cast("+column+" as date) as day_key,count(*) as total from loan where "
                    +column+">=? and "+column+"<? group by cast("+column+" as date)",
                    start.atStartOfDay(),today.plusDays(1).atStartOfDay())) {
                stats.get(r.date("dayKey")).put(column.startsWith("b")?"borrowed":"returned",r.num("total"));
            }
        }
        return new ArrayList<>(stats.values());
    }
}
