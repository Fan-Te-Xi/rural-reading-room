package cn.shuxiang.room.dto.loan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 借书弹窗提交的 JSON 只有两个字段。{@code @NotBlank} 拒绝空值和纯空格，{@code @Size} 限制字符数。经办人由登录会话提供。
 *
 * @param cardNo 读者借阅证号，例如 QH0002，用来查找 member 表里的读者
 * @param barcode 贴在具体一册书上的馆藏码，例如 TS00046-001，用来查找 copy 表里的实物
 */
public record CheckoutRequest(
        @NotBlank @Size(max = 32) String cardNo, @NotBlank @Size(max = 40) String barcode) {}
