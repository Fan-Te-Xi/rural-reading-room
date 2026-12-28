package cn.shuxiang.room.dto.loan;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 续借时提交页面显示的次数，由后端计算新的应还日期。
 *
 * @param renewed 页面显示的已续借次数。第一次续借提交 0，成功后数据库才改为 1
 */
public record RenewRequest(
        // 已续借次数，第一次续借时填 0。
        @NotNull @Min(0) Integer renewed) {}
