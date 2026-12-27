package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 馆藏复本，一册一码。对应 qinghe_library.copy 表的一行。
 *
 * @param id 复本编号，主键
 * @param bookId 所属书目编号，关联 book
 * @param barcode 馆藏码，唯一
 * @param state 状态，AVAILABLE 在架、ON_LOAN 在借、REPAIR 维修、RETIRED 注销
 * @param createdAt 入库时间
 */
public record Copy(Long id, Long bookId, String barcode, String state, LocalDateTime createdAt) {}
