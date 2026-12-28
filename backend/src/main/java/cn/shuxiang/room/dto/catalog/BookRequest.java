package cn.shuxiang.room.dto.catalog;

import cn.shuxiang.room.exception.Problem;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * 新增时 quantity 决定首批入库数量。ISBN 属于书目，barcode 属于实物，编辑书目不会直接改库存。
 *
 * @param title 书名，例如《边城》
 * @param author 作者姓名
 * @param isbn 书号，同一版本的多册图书共用，捐赠书没有书号时可留空
 * @param publisher 出版社，可留空
 * @param category 用于检索的图书分类
 * @param shelf 归还后应放回的书架位置
 * @param quantity 新建时的入库册数，不填默认为 1，后续增补走单独接口
 * @param rev 编辑时带回原版本，防止两位馆员同时修改同一书目
 */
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
