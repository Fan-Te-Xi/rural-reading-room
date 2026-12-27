package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 阅读活动。对应 qinghe_library.reading_event 表的一行。
 *
 * @param id 活动编号，主键
 * @param title 活动标题
 * @param kind 活动类别
 * @param location 活动地点
 * @param host 主持人或负责人
 * @param startsAt 开始时间
 * @param endsAt 结束时间
 * @param capacity 人数上限
 * @param description 活动说明
 * @param state 草稿、待审、已发布、已驳回、已取消或已结束
 * @param creatorId 创建账号编号，关联 app_user
 * @param rev 并发修改版本号
 */
public record ReadingEvent(
        Long id,
        String title,
        String kind,
        String location,
        String host,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        Integer capacity,
        String description,
        String state,
        Long creatorId,
        Integer rev) {}
