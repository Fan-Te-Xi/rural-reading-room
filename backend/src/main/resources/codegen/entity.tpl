package cn.shuxiang.room.generated.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import java.time.LocalDateTime;

/** 扩展表的字段由生成器按表单类型生成。 */
@TableName("@@table@@")
public class @@class@@Entity {
    @TableId(type = IdType.AUTO)
    private Long id;

@@properties@@
    private Long creatorId;
    private LocalDateTime createdAt;
    private Integer rev;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCreatorId() { return creatorId; }
    public void setCreatorId(Long creatorId) { this.creatorId = creatorId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Integer getRev() { return rev; }
    public void setRev(Integer rev) { this.rev = rev; }
@@methods@@
}
