package cn.shuxiang.room;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/** 阅读活动从草稿、提审到报名与签到的接口。reading_event 存放场次，signup 关联活动和读者。 */
@RestController
@RequestMapping("/api/events")
public class EventController {
    private static final String READ = "hasAuthority('event.read')";
    private static final String EDIT = "hasAuthority('event.edit')";
    private static final String ATTEND = "hasAuthority('event.attend')";
    private final Store db;
    private final FlowEngine engine;

    public EventController(Store db, FlowEngine engine) {
        this.db = db;
        this.engine = engine;
    }

    static final String SELECT =
            """
select e.*,(select count(*) from signup s where s.event_id=e.id) as registered,
    (select count(*) from signup s where s.event_id=e.id and s.checked_at is not null) as attended
from reading_event e
""";

    /** 按角色限制可见场次，汇总报名与签到情况。读者可以判断自己是否已报名，无需读取他人名单。 */
    @GetMapping
    @PreAuthorize(READ)
    public Store.Page list(
            @AuthenticationPrincipal Actor actor,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "all") String state,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "9") int size) {
        String term = Store.search(q);
        String sql =
                SELECT
                        + """
where (lower(e.title) like ? escape '!' or lower(e.location) like ? escape '!'
or lower(e.kind) like ? escape '!')
""";
        var args = new ArrayList<Object>(List.of(term, term, term));
        if (!actor.can("event.edit")) sql += " and e.state in ('PUBLISHED','FINISHED','CANCELLED')";
        if (mine) {
            sql += " and exists(select 1 from signup s where s.event_id=e.id and s.member_id=?)";
            args.add(actor.readerId());
        }
        if (state.equals("upcoming")) {
            sql += " and e.state='PUBLISHED' and e.ends_at>?";
            args.add(db.now());
        } else if (!state.equals("all")) {
            sql += " and e.state=?";
            args.add(state);
        }
        String order = state.equals("upcoming") ? "e.starts_at,e.id" : "e.id desc";
        Store.Page result = db.page(sql, order, page, size, args.toArray());
        if (actor.memberId() != null) {
            var mineRows =
                    db.rows(
                            "select event_id,checked_at from signup where member_id=?",
                            actor.memberId());
            Map<Long, Row> byEvent = new HashMap<>();
            mineRows.forEach(row -> byEvent.put(row.num("eventId"), row));
            result.items()
                    .forEach(
                            row -> {
                                Row signup = byEvent.get(row.id());
                                row.put("signed", signup != null);
                                row.put(
                                        "checked",
                                        signup != null && signup.get("checkedAt") != null);
                            });
        }
        return result;
    }

    /** startsAt、endsAt 是书屋当地时间，capacity 为可报名人数，rev 表示编辑时加载的版本。 */
    public record EventInput(
            @NotBlank @Size(max = 100) String title,
            @NotBlank @Size(max = 30) String kind,
            @NotBlank @Size(max = 80) String location,
            @NotBlank @Size(max = 40) String host,
            @NotNull LocalDateTime startsAt,
            @NotNull LocalDateTime endsAt,
            @Min(1) @Max(10000) int capacity,
            @Size(max = 3000) String description,
            Integer rev) {
        /** 结束时间要同时晚于开始时间和当前时间，容量限制由上面的 @Min 和 @Max 检查。 */
        void validate(Store db) {
            Problem.check(
                    endsAt.isAfter(startsAt) && endsAt.isAfter(db.now()), "结束时间必须晚于开始时间和当前时间");
        }
    }

    /** 新活动从草稿开始，creator_id 取自当前登录账号。审批通过后才开放报名。 */
    @PostMapping
    @PreAuthorize(EDIT)
    @Transactional
    public Row create(@AuthenticationPrincipal Actor actor, @Valid @RequestBody EventInput e) {
        e.validate(db);
        long id =
                db.insert(
                        """
insert into reading_event(title,kind,location,host,starts_at,ends_at,capacity,description,state,creator_id)
values(?,?,?,?,?,?,?,?,'DRAFT',?)
""",
                        e.title.strip(),
                        e.kind.strip(),
                        e.location.strip(),
                        e.host.strip(),
                        e.startsAt,
                        e.endsAt,
                        e.capacity,
                        CatalogController.clean(e.description),
                        actor.id());
        db.audit(actor, "新建阅读活动", e.title);
        return db.one(SELECT + " where e.id=?", id);
    }

    /** 核对版本及可编辑状态再更新活动，防止旧页面覆盖已经送审的内容。 */
    @PutMapping("/{id}")
    @PreAuthorize(EDIT)
    @Transactional
    public Row update(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody EventInput e) {
        e.validate(db);
        db.change(
                """
update reading_event set title=?,kind=?,location=?,host=?,starts_at=?,ends_at=?,capacity=?,
    description=?,state='DRAFT',rev=rev+1 where id=? and rev=? and state in ('DRAFT','REJECTED')
""",
                e.title.strip(),
                e.kind.strip(),
                e.location.strip(),
                e.host.strip(),
                e.startsAt,
                e.endsAt,
                e.capacity,
                CatalogController.clean(e.description),
                id,
                e.rev);
        db.audit(actor, "修改阅读活动", e.title);
        return db.one(SELECT + " where e.id=?", id);
    }

    /** flowId 指定发布审批模板。rev 表示提交者实际看过的活动版本。 */
    public record Submit(@Positive long flowId, @NotNull Integer rev) {}

    /** 锁定并核对活动，发起 EVENT 流程。申请与待审状态在同一事务提交，返回审批实例编号。 */
    @PostMapping("/{id}/submit")
    @PreAuthorize(EDIT)
    @Transactional
    public Map<String, Long> submit(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @Valid @RequestBody Submit s) {
        Row event = locked(id);
        Problem.check(event.time("endsAt").isAfter(db.now()), "活动时间已过，请调整场次");
        db.change(
                "update reading_event set state='PENDING',rev=rev+1 where id=? and rev=? and state"
                    + " in ('DRAFT','REJECTED')",
                id,
                s.rev);
        long flow = engine.start(actor, s.flowId, "EVENT", id, event.str("title"), event);
        return Map.of("flowId", flow);
    }

    /** 撤销场次前检查已有的签到记录，避免把已经有人参加的活动当成临时取消。 */
    @PostMapping("/{id}/cancel")
    @PreAuthorize(EDIT)
    @Transactional
    public void cancel(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        Row event = locked(id);
        Problem.check(
                db.count(
                                "select count(*) from signup where event_id=? and checked_at is not"
                                    + " null",
                                id)
                        == 0,
                "已有读者签到，请选择结束活动");
        db.change(
                "update reading_event set state='CANCELLED',rev=rev+1 where id=? and state in"
                    + " ('PUBLISHED','DRAFT','REJECTED')",
                id);
        db.audit(actor, "取消活动", event.str("title"));
    }

    /** 按活动状态和开始时间判断能否手动结束。结束后保留报名与签到明细。 */
    @PostMapping("/{id}/finish")
    @PreAuthorize(EDIT)
    @Transactional
    public void finish(@PathVariable long id, @AuthenticationPrincipal Actor actor) {
        Row event = locked(id);
        Problem.check(!db.now().isBefore(event.time("startsAt")), "活动尚未开始");
        db.change(
                "update reading_event set state='FINISHED',rev=rev+1 where id=? and"
                    + " state='PUBLISHED'",
                id);
        db.audit(actor, "结束活动", event.str("title"));
    }

    /** 所有会改变场次状态或名额的操作都先锁同一行，锁一直持有到当前事务结束。 */
    private Row locked(long id) {
        return db.one("select * from reading_event where id=? for update", id);
    }

    /** 按活动编号查询名单，联查借阅证、报名时间和签到时间。需要签到管理权限。 */
    @GetMapping("/{id}/signups")
    @PreAuthorize(ATTEND)
    public List<Row> signups(@PathVariable long id) {
        return db.rows(
                """
                select s.id,s.member_id,m.name,m.card_no,s.registered_at,s.checked_at
                from signup s join member m on m.id=s.member_id where s.event_id=? order by s.id
                """,
                id);
    }

    /** 导出指定场次的签到名单并留痕。导出权限和查看活动权限分开控制。 */
    @GetMapping("/{id}/export")
    @PreAuthorize("hasAuthority('event.attend') and hasAuthority('report.export')")
    public ResponseEntity<byte[]> export(
            @PathVariable long id, @AuthenticationPrincipal Actor actor) {
        var file = new Csv("姓名", "借阅证号", "报名时间", "签到时间", "状态");
        for (var r : signups(id))
            file.add(
                    r.str("name"),
                    r.str("cardNo"),
                    r.time("registeredAt"),
                    r.time("checkedAt"),
                    r.get("checkedAt") == null ? "未签到" : "已签到");
        db.audit(actor, "导出活动名单", "活动 #" + id);
        return file.send("event-" + id);
    }

    /** 馆员代报时传入读者主键。读者自助报名时由后端从会话确定本人身份。 */
    public record Signup(Long memberId) {}

    /** 锁定场次后依次检查报名时间、借阅证、重复报名和剩余人数，再写入 signup。 */
    @PostMapping("/{id}/signups")
    @PreAuthorize("hasAnyAuthority('event.attend','self')")
    @Transactional
    public Map<String, Long> register(
            @PathVariable long id,
            @AuthenticationPrincipal Actor actor,
            @RequestBody Signup input) {
        Long member = input.memberId;
        // 自助报名只允许使用本人的借阅证。即使直接提交别人的编号也不能代报。
        if (!actor.can("event.attend")) {
            Problem.allow(member == null || Objects.equals(member, actor.memberId()));
            member = actor.readerId();
        }
        Problem.check(member != null, "请先选择读者");
        // 先锁定活动行，再判断剩余名额。第二个请求必须等第一个提交后才能重新计数。
        Row event = locked(id);
        Problem.check(
                "PUBLISHED".equals(event.str("state")) && db.now().isBefore(event.time("endsAt")),
                "不在报名时间内");
        Problem.check(
                db.one("select active from member where id=? for update", member).flag("active"),
                "借阅证已停用");
        if (db.count("select count(*) from signup where event_id=? and member_id=?", id, member)
                > 0) throw Problem.conflict("该读者已报名");
        if (db.count("select count(*) from signup where event_id=?", id) >= event.num("capacity"))
            throw Problem.conflict("名额已满");
        long signup =
                db.insert(
                        "insert into signup(event_id,member_id,registered_at) values(?,?,?)",
                        id,
                        member,
                        db.now());
        db.audit(actor, "活动报名", event.str("title") + " / 读者 #" + member);
        return Map.of("id", signup);
    }

    /** 馆员可代办，读者只能取消本人报名。仅删除未签到记录，成功后自然释放一个名额。 */
    @DeleteMapping("/{id}/signups/{memberId}")
    @PreAuthorize("hasAnyAuthority('event.attend','self')")
    @Transactional
    public void remove(
            @PathVariable long id,
            @PathVariable long memberId,
            @AuthenticationPrincipal Actor actor) {
        Problem.allow(actor.can("event.attend") || Objects.equals(actor.memberId(), memberId));
        Row event = locked(id);
        Problem.check(
                "PUBLISHED".equals(event.str("state")) && db.now().isBefore(event.time("endsAt")),
                "报名已关闭");
        db.change(
                "delete from signup where event_id=? and member_id=? and checked_at is null",
                id,
                memberId);
        db.audit(actor, "取消报名", event.str("title") + " / 读者 #" + memberId);
    }

    /** 从开始前 30 分钟至结束时刻可签到。只更新签到时间为空的行，重复请求不会改写首次时间。 */
    @PostMapping("/{id}/signups/{memberId}/check-in")
    @PreAuthorize(ATTEND)
    @Transactional
    public void checkIn(
            @PathVariable long id,
            @PathVariable long memberId,
            @AuthenticationPrincipal Actor actor) {
        Row event = locked(id);
        LocalDateTime now = db.now();
        Problem.check(
                "PUBLISHED".equals(event.str("state"))
                        && !now.isBefore(event.time("startsAt").minusMinutes(30))
                        && !now.isAfter(event.time("endsAt")),
                "签到时间为活动开始前 30 分钟至活动结束");
        db.change(
                "update signup set checked_at=? where event_id=? and member_id=? and checked_at is"
                    + " null",
                now,
                id,
                memberId);
        db.audit(actor, "活动签到", event.str("title") + " / 读者 #" + memberId);
    }
}
