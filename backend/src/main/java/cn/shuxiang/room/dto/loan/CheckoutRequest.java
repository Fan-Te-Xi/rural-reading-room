package cn.shuxiang.room.dto.loan;

import jakarta.validation.constraints.*;

import java.util.*;

/** cardNo 为读者借阅证号，barcode 为本次借走的那一册馆藏码。ISBN 无法区分同一本书的多册实物。 */
public record CheckoutRequest(
        @NotBlank @Size(max = 32) String cardNo, @NotBlank @Size(max = 40) String barcode) {}
