package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 馆藏复本，一册一码。对应 qinghe_library.copy 表的一行。 {@code @TableName} 告诉 MyBatis-Plus
 * 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("copy")
public class Copy {
    /** 馆藏复本编号，每一册实体书都有自己的编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 这册书所属的书目编号，对应 Book 的 id。 */
    private Long bookId;

    /** 馆藏码，借还书时用它识别具体的一册书。 */
    private String barcode;

    /** 馆藏状态，AVAILABLE 表示在架，ON_LOAN 表示在借，REPAIR 表示维修，RETIRED 表示注销。 */
    private String state;

    /** 这册书的入库时间。 */
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getBookId() {
        return bookId;
    }

    public void setBookId(Long bookId) {
        this.bookId = bookId;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
