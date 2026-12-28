package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.event.EventRequest;
import cn.shuxiang.room.dto.event.SignupRequest;
import cn.shuxiang.room.dto.event.SubmitEventRequest;
import cn.shuxiang.room.security.Actor;

import org.springframework.http.ResponseEntity;

import java.util.*;

/** 阅读活动业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.EventServiceImpl}。 */
public interface EventService {
    /** 按角色限制可见场次，汇总报名与签到情况。读者可以判断自己是否已报名，无需读取他人名单。 */
    PageResult list(Actor actor, String q, String state, boolean mine, int page, int size);

    /** 新活动从草稿开始，creator_id 取自当前登录账号。审批通过后才开放报名。 */
    Row create(Actor actor, EventRequest e);

    /** 核对版本及可编辑状态再更新活动，防止旧页面覆盖已经送审的内容。 */
    Row update(long id, Actor actor, EventRequest e);

    /** 锁定并核对活动，发起 EVENT 流程。申请与待审状态在同一事务提交，返回审批实例编号。 */
    Map<String, Long> submit(long id, Actor actor, SubmitEventRequest s);

    /** 撤销场次前检查已有的签到记录，避免把已经有人参加的活动当成临时取消。 */
    void cancel(long id, Actor actor);

    /** 按活动状态和开始时间判断能否手动结束。结束后保留报名与签到明细。 */
    void finish(long id, Actor actor);

    /** 按活动编号查询名单，联查借阅证、报名时间和签到时间。需要签到管理权限。 */
    List<Row> signups(long id);

    /** 导出指定场次的签到名单并留痕。导出权限和查看活动权限分开控制。 */
    ResponseEntity<byte[]> export(long id, Actor actor);

    /** 例如活动只剩 1 个名额，两人同时点击报名。{@code @Transactional} 让场次锁一直保留到报名写入完成，后一个请求重新计数就能看到已经满员。 */
    Map<String, Long> register(long id, Actor actor, SignupRequest input);

    /** 馆员可代办，读者只能取消本人报名。仅删除未签到记录，成功后自然释放一个名额。 */
    void remove(long id, long memberId, Actor actor);

    /** 从开始前 30 分钟至结束时刻可签到。只更新签到时间为空的行，重复请求不会改写首次时间。 */
    void checkIn(long id, long memberId, Actor actor);
}
