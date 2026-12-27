package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.*;

import java.util.*;

/** quantity 是本次增加的册数。指定自定义馆藏码时仅允许添加一册。 */
public record AddCopiesRequest(@Min(1) @Max(100) int quantity, @Size(max = 40) String barcode) {}
