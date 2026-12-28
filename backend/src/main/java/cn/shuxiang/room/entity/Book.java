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
    /** 书目编号，同一本书的多册实物共用一个书目编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 国际标准书号，没有书号时可留空。 */
    private String isbn;

    /** 图书名称。 */
    private String title;

    /** 图书的作者或编者。 */
    private String author;

    /** 出版社名称。 */
    private String publisher;

    /** 图书分类，例如文学或科普。 */
    private String category;

    /** 图书默认存放的书架位置。 */
    private String shelf;

    /** 录入书目信息的时间。 */
    private LocalDateTime createdAt;

    /** 书目版本号，防止同时编辑时覆盖他人的修改。 */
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
