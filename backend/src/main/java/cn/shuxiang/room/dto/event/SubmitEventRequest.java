package cn.shuxiang.room.dto.event;

import jakarta.validation.constraints.*;

import java.util.*;

/** flowId 指定发布审批模板。rev 表示提交者实际看过的活动版本。 */
public record SubmitEventRequest(@Positive long flowId, @NotNull Integer rev) {}
