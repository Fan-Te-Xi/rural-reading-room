package cn.shuxiang.room.dto.event;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * flowId 指定发布审批模板。rev 表示提交者实际看过的活动版本。
 *
 * @param flowId 本次活动选用的审批流程模板编号
 * @param rev 发起人看到的活动版本，内容变了就要重新确认
 */
public record SubmitEventRequest(@Positive long flowId, @NotNull Integer rev) {}
