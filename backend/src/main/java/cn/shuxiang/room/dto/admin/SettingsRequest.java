package cn.shuxiang.room.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 管理员保存书屋名称和借阅规则时提交的设置。
 *
 * @param roomName 登录页显示的书屋名称
 * @param loanDays 借期天数，例如借出日加 30 天得到应还日
 * @param loanLimit 一个人同时能持有的册数，已归还的不计入
 * @param renewLimit 每张借单最多可以续借几次，0 表示不可续借
 * @param blockOverdue 为真时，有逾期未还图书的读者不能借书或续借
 * @param rev 保存时和数据库版本比较，防止旧页面覆盖新设置
 */
public record SettingsRequest(
        // 书屋名称。
        @NotBlank @Size(max = 60) String roomName,

        // 每次借书或续借的天数。
        @Min(1) @Max(365) int loanDays,

        // 每位读者同时可借的最大册数。
        @Min(1) @Max(50) int loanLimit,

        // 每张借阅单最多可续借的次数。
        @Min(0) @Max(10) int renewLimit,

        // 有逾期未还的书时，是否禁止借书和续借。
        boolean blockOverdue,

        // 书屋设置的版本号。
        @NotNull Integer rev) {}
