package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 为已有书目增加馆藏时提交的入库信息。
 *
 * @param quantity 本次新增的册数，例如再收到三本同版赠书就填 3
 * @param barcode 自定义馆藏码，填写时一次只能增加一册，留空由系统生成
 */
public record AddCopiesRequest(
        // 本次新增的图书册数。
        @Min(1) @Max(100) int quantity,

        // 馆藏码，留空时由系统生成。
        @Size(max = 40) String barcode) {}
