package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 图书书目。对应 qinghe_library.book 表的一行。
 *
 * @param id 书目编号，主键
 * @param isbn 国际标准书号，可为空
 * @param title 书名
 * @param author 作者或编者
 * @param publisher 出版社
 * @param category 图书类别
 * @param shelf 默认书架位置
 * @param createdAt 建档时间
 * @param rev 并发修改版本号
 */
public record Book(
        Long id,
        String isbn,
        String title,
        String author,
        String publisher,
        String category,
        String shelf,
        LocalDateTime createdAt,
        Integer rev) {}
