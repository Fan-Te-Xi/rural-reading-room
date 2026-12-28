package cn.shuxiang.room.dto.loan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 借书时只提交证号和馆藏码，经办人由后端从登录会话中获取。
 *
 * @param cardNo 读者借阅证号，例如 QH0002，用来查找 member 表里的读者
 * @param barcode 贴在具体一册书上的馆藏码，例如 TS00046-001，用来查找 copy 表里的实物
 */
public record CheckoutRequest(
        // 借书人的借阅证号。
        @NotBlank @Size(max = 32) String cardNo,

        // 要借出的那一册书的馆藏码。
        @NotBlank @Size(max = 40) String barcode) {}
