package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 图书书目。对应 qinghe_library.book 表的一行。 {@code @TableName} 告诉 MyBatis-Plus 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("book")
public class Book {
    /** 书目编号，主键。 */
    // 数据库自动分配主键，insert 成功后会把新编号写回 id。
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 国际标准书号，可为空。 */
    private String isbn;

    /** 书名。 */
    private String title;

    /** 作者或编者。 */
    private String author;

    /** 出版社。 */
    private String publisher;

    /** 图书类别。 */
    private String category;

    /** 默认书架位置。 */
    private String shelf;

    /** 建档时间。 */
    private LocalDateTime createdAt;

    /** 并发修改版本号。 */
    private Integer rev;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getShelf() {
        return shelf;
    }

    public void setShelf(String shelf) {
        this.shelf = shelf;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }
}
