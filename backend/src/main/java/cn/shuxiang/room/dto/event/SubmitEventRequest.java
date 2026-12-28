package cn.shuxiang.room.dto.event;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 将阅读活动提交给指定的审批流程。
 *
 * @param flowId 本次活动选用的审批流程模板编号
 * @param rev 发起人看到的活动版本，内容变了就要重新确认
 */
public record SubmitEventRequest(
        // 活动发布所用的审批模板编号。
        @Positive long flowId,

        // 送审时的活动版本号。
        @NotNull Integer rev) {}
