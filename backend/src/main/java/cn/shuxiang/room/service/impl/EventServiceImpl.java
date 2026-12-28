package cn.shuxiang.room.service.impl;

import cn.shuxiang.room.common.Csv;
import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.common.Text;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.event.EventRequest;
import cn.shuxiang.room.dto.event.SignupRequest;
import cn.shuxiang.room.dto.event.SubmitEventRequest;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.entity.Signup;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.mapper.MemberMapper;
import cn.shuxiang.room.mapper.ReadingEventMapper;
import cn.shuxiang.room.mapper.SignupMapper;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.EventService;
import cn.shuxiang.room.service.FlowEngineService;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** 阅读活动发布、报名与签到。由 EventController 传入已校验的参数。 */
@Service
public class EventServiceImpl implements EventService {
    /** 查询活动资料并更新活动状态。 */
    private final ReadingEventMapper readingEventMapper;

    /** 管理活动报名、取消报名和签到记录。 */
    private final SignupMapper signupMapper;

    /** 报名前核对读者的借阅证状态。 */
    private final MemberMapper memberMapper;

    /** 发起阅读活动的发布审批。 */
    private final FlowEngineService engine;

    /** 获取活动办理时间并记录操作日志。 */
    private final RoomSupport db;

    public EventServiceImpl(
            ReadingEventMapper readingEventMapper,
            SignupMapper signupMapper,
            MemberMapper memberMapper,
            FlowEngineService engine,
            RoomSupport db) {
        this.readingEventMapper = readingEventMapper;
        this.signupMapper = signupMapper;
        this.memberMapper = memberMapper;
        this.engine = engine;
        this.db = db;
    }

    /** 按角色限制可见场次，汇总报名与签到情况。读者可以判断自己是否已报名，无需读取他人名单。 */
    @Override
    public PageResult list(Actor actor, String q, String state, boolean mine, int page, int size) {
        PageResult result =
                PageResult.from(
                        readingEventMapper.events(
                                PageResult.request(page, size),
                                RoomSupport.search(q),
                                state,
                                actor.can("event.edit"),
                                mine ? actor.readerId() : null,
                                db.now()));
        if (actor.memberId() != null) {
            var mineRows = signupMapper.forReader(actor.memberId());
            Map<Long, Signup> byEvent = new HashMap<>();
            mineRows.forEach(row -> byEvent.put(row.getEventId(), row));
            result.items()
                    .forEach(
                            row -> {
                                Signup signup = byEvent.get(row.id());
                                row.put("signed", signup != null);
                                row.put("checked", signup != null && signup.getCheckedAt() != null);
                            });
        }
        return result;
    }

    /** 新活动从草稿开始，creator_id 取自当前登录账号。审批通过后才开放报名。 */
    @Transactional
    @Override
    public Row create(Actor actor, EventRequest e) {
        validate(e);
        ReadingEvent draft = draftFrom(e);
        draft.setCreatorId(actor.id());
        Problem.changed(readingEventMapper.insert(draft));
        long id = draft.getId();
        db.audit(actor, "新建阅读活动", e.title());
        return Problem.require(readingEventMapper.detail(id));
    }

    /** 核对版本及可编辑状态再更新活动，防止旧页面覆盖已经送审的内容。 */
    @Transactional
    @Override
    public Row update(long id, Actor actor, EventRequest e) {
        validate(e);
        ReadingEvent draft = draftFrom(e);
        draft.setId(id);
        draft.setRev(e.rev());
        Problem.changed(readingEventMapper.edit(draft));
        db.audit(actor, "修改阅读活动", e.title());
        return Problem.require(readingEventMapper.detail(id));
    }

    /** 锁定并核对活动，发起 EVENT 流程。申请与待审状态在同一事务提交，返回审批实例编号。 */
    @Transactional
    @Override
    public Map<String, Long> submit(long id, Actor actor, SubmitEventRequest s) {
        ReadingEvent event = Problem.require(readingEventMapper.lock(id));
        Problem.check(event.getEndsAt().isAfter(db.now()), "活动时间已过，请调整场次");
        Problem.changed(readingEventMapper.submit(id, s.rev()));
        long flow = engine.start(actor, s.flowId(), "EVENT", id, event.getTitle(), event);
        return Map.of("flowId", flow);
    }

    /** 撤销场次前检查已有的签到记录，避免把已经有人参加的活动当成临时取消。 */
    @Transactional
    @Override
    public void cancel(long id, Actor actor) {
        ReadingEvent event = Problem.require(readingEventMapper.lock(id));
        Problem.check(signupMapper.attendedCount(id) == 0, "已有读者签到，请选择结束活动");
        Problem.changed(readingEventMapper.cancel(id));
        db.audit(actor, "取消活动", event.getTitle());
    }

    /** 按活动状态和开始时间判断能否手动结束。结束后保留报名与签到明细。 */
    @Transactional
    @Override
    public void finish(long id, Actor actor) {
        ReadingEvent event = Problem.require(readingEventMapper.lock(id));
        Problem.check(!db.now().isBefore(event.getStartsAt()), "活动尚未开始");
        Problem.changed(readingEventMapper.finish(id));
        db.audit(actor, "结束活动", event.getTitle());
    }

    /** 按活动编号查询名单，联查借阅证、报名时间和签到时间。需要签到管理权限。 */
    @Override
    public List<Row> signups(long id) {
        return signupMapper.signups(id);
    }

    /** 导出指定场次的签到名单并留痕。导出权限和查看活动权限分开控制。 */
    @Override
    public ResponseEntity<byte[]> export(long id, Actor actor) {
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

    /** 例如活动只剩 1 个名额，两人同时点击报名。{@code @Transactional} 让场次锁一直保留到报名写入完成，后一个请求重新计数就能看到已经满员。 */
    @Transactional
    @Override
    public Map<String, Long> register(long id, Actor actor, SignupRequest input) {
        Long member = input.memberId();
        // 自助报名只允许使用本人的借阅证。即使直接提交别人的编号也不能代报。
        if (!actor.can("event.attend")) {
            Problem.allow(member == null || Objects.equals(member, actor.memberId()));
            member = actor.readerId();
        }
        Problem.check(member != null, "请先选择读者");
        // 先锁定活动行，再判断剩余名额。第二个请求必须等第一个提交后才能重新计数。
        ReadingEvent event = Problem.require(readingEventMapper.lock(id));
        Problem.check(
                "PUBLISHED".equals(event.getState()) && db.now().isBefore(event.getEndsAt()),
                "不在报名时间内");
        Problem.check(Problem.require(memberMapper.lockActive(member)), "借阅证已停用");
        if (signupMapper.exists(
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, member))) throw Problem.conflict("该读者已报名");
        if (signupMapper.selectCount(Wrappers.<Signup>lambdaQuery().eq(Signup::getEventId, id))
                >= event.getCapacity()) throw Problem.conflict("名额已满");
        Signup entry = new Signup();
        entry.setEventId(id);
        entry.setMemberId(member);
        entry.setRegisteredAt(db.now());
        Problem.changed(signupMapper.insert(entry));
        long signup = entry.getId();
        db.audit(actor, "活动报名", event.getTitle() + " / 读者 #" + member);
        return Map.of("id", signup);
    }

    /** 馆员可代办，读者只能取消本人报名。仅删除未签到记录，成功后自然释放一个名额。 */
    @Transactional
    @Override
    public void remove(long id, long memberId, Actor actor) {
        Problem.allow(actor.can("event.attend") || Objects.equals(actor.memberId(), memberId));
        ReadingEvent event = Problem.require(readingEventMapper.lock(id));
        Problem.check(
                "PUBLISHED".equals(event.getState()) && db.now().isBefore(event.getEndsAt()),
                "报名已关闭");
        Problem.changed(signupMapper.cancelSignup(id, memberId));
        db.audit(actor, "取消报名", event.getTitle() + " / 读者 #" + memberId);
    }

    /** 从开始前 30 分钟至结束时刻可签到。只更新签到时间为空的行，重复请求不会改写首次时间。 */
    @Transactional
    @Override
    public void checkIn(long id, long memberId, Actor actor) {
        ReadingEvent event = Problem.require(readingEventMapper.lock(id));
        LocalDateTime now = db.now();
        Problem.check(
                "PUBLISHED".equals(event.getState())
                        && !now.isBefore(event.getStartsAt().minusMinutes(30))
                        && !now.isAfter(event.getEndsAt()),
                "签到时间为活动开始前 30 分钟至活动结束");
        // 报名 18 人、签到 6 人时，再给一人签到，结果应是报名 18 人、签到 7 人。
        Problem.changed(signupMapper.checkIn(id, memberId, now));
        db.audit(actor, "活动签到", event.getTitle() + " / 读者 #" + memberId);
    }

    /** 结束时间要同时晚于开始时间和当前时间，容量限制由 EventRequest 的 {@code @Min} 和 {@code @Max} 检查。 */
    private void validate(EventRequest e) {
        Problem.check(
                e.endsAt().isAfter(e.startsAt()) && e.endsAt().isAfter(db.now()),
                "结束时间必须晚于开始时间和当前时间");
    }

    /** 页面不能自行指定已发布，新增和重编统一从草稿开始。 */
    private ReadingEvent draftFrom(EventRequest e) {
        ReadingEvent draft = new ReadingEvent();
        draft.setTitle(e.title().strip());
        draft.setKind(e.kind().strip());
        draft.setLocation(e.location().strip());
        draft.setHost(e.host().strip());
        draft.setStartsAt(e.startsAt());
        draft.setEndsAt(e.endsAt());
        draft.setCapacity(e.capacity());
        draft.setDescription(Text.clean(e.description()));
        draft.setState("DRAFT");
        return draft;
    }
}
