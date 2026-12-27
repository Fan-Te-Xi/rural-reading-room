package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 活动报名与签到。对应 qinghe_library.signup 表的一行。
 *
 * @param id 报名编号，主键
 * @param eventId 参加的活动编号，关联 reading_event
 * @param memberId 报名读者编号，同一场次不可重复，关联 member
 * @param registeredAt 报名时间
 * @param checkedAt 签到时间，未签到时为空
 */
public record Signup(
        Long id,
        Long eventId,
        Long memberId,
        LocalDateTime registeredAt,
        LocalDateTime checkedAt) {}
