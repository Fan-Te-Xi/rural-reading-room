package cn.shuxiang.room.dto.loan;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 续借只提交旧次数。{@code @NotNull} 拒绝漏填，{@code @Min}(0) 拒绝负数。新的应还日由服务端计算。
 *
 * @param renewed 页面显示的已续借次数。第一次续借提交 0，成功后数据库才改为 1
 */
public record RenewRequest(@NotNull @Min(0) Integer renewed) {}
