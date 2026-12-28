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
    /** 复本编号，主键。 */
    // 数据库自动分配主键，insert 成功后会把新编号写回 id。
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属书目编号，关联 book。 */
    private Long bookId;

    /** 馆藏码，唯一。 */
    private String barcode;

    /** 状态，AVAILABLE 在架、ON_LOAN 在借、REPAIR 维修、RETIRED 注销。 */
    private String state;

    /** 入库时间。 */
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
