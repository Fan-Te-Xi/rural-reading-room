package cn.shuxiang.room.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * loanDays 按自然日计算。loanLimit 限制同时在借册数，renewLimit 限制每笔续借次数。rev 用于识别旧页面。
 *
 * @param roomName 登录页显示的书屋名称
 * @param loanDays 借期天数，例如借出日加 30 天得到应还日
 * @param loanLimit 一个人同时能持有的册数，已归还的不计入
 * @param renewLimit 每张借单最多可以续借几次，0 表示不可续借
 * @param blockOverdue 为真时，有逾期未还的读者不能再借书
 * @param rev 保存时和数据库版本比较，防止旧页面覆盖新设置
 */
public record SettingsRequest(
        @NotBlank @Size(max = 60) String roomName,
        @Min(1) @Max(365) int loanDays,
        @Min(1) @Max(50) int loanLimit,
        @Min(0) @Max(10) int renewLimit,
        boolean blockOverdue,
        @NotNull Integer rev) {}
