package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * quantity 是本次增加的册数。指定自定义馆藏码时仅允许添加一册。
 *
 * @param quantity 本次新增的册数，例如再收到三本同版赠书就填 3
 * @param barcode 自定义馆藏码，填写时一次只能增加一册，留空由系统生成
 */
public record AddCopiesRequest(@Min(1) @Max(100) int quantity, @Size(max = 40) String barcode) {}
