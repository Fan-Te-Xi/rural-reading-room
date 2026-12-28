package cn.shuxiang.room.dto.event;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * startsAt、endsAt 是书屋当地时间，capacity 为可报名人数，rev 表示编辑时加载的版本。
 *
 * @param title 活动标题，例如亲子绘本共读时光
 * @param kind 活动类别，用于区分读书会等不同形式
 * @param location 活动举办地点
 * @param host 主持人或负责人
 * @param startsAt 书屋当地的开始时间，提前 30 分钟开放签到
 * @param endsAt 结束时间，必须晚于开始时间和保存时的当前时间
 * @param capacity 最多容纳多少人，报名时还会检查剩余名额
 * @param description 活动介绍，可留空
 * @param rev 编辑时提交原版本，防止覆盖已经送审的活动
 */
public record EventRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 30) String kind,
        @NotBlank @Size(max = 80) String location,
        @NotBlank @Size(max = 40) String host,
        @NotNull LocalDateTime startsAt,
        @NotNull LocalDateTime endsAt,
        @Min(1) @Max(10000) int capacity,
        @Size(max = 3000) String description,
        Integer rev) {}
