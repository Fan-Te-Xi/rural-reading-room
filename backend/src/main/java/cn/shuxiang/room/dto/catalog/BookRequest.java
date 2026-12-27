package cn.shuxiang.room.dto.catalog;

import cn.shuxiang.room.exception.Problem;

import jakarta.validation.constraints.*;

import java.util.*;

/** 新增时 quantity 决定首批入库数量。ISBN 属于书目，barcode 属于实物，编辑书目不会直接改库存。 */
public record BookRequest(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 80) String author,
        @Size(max = 25) String isbn,
        @Size(max = 100) String publisher,
        @NotBlank @Size(max = 30) String category,
        @NotBlank @Size(max = 50) String shelf,
        @Min(1) @Max(100) Integer quantity,
        Integer rev) {
    /** 统一处理书号格式，允许没有 ISBN 的捐赠书登记入库。 */
    public String normalizedIsbn() {
        if (isbn == null || isbn.isBlank()) return null;
        String code = isbn.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
        Problem.check(code.matches("(\\d{9}[\\dX]|\\d{13})"), "请输入 10 位或 13 位 ISBN，也可留空");
        return code;
    }
}
