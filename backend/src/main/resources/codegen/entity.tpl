package cn.shuxiang.room.generated.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import java.time.LocalDateTime;

/** 扩展表的字段由生成器按表单类型生成。 */
@TableName("@@table@@")
public class @@class@@Entity {
    /** 记录编号，由数据库自动生成。 */
    @TableId(type = IdType.AUTO)
    private Long id;

@@properties@@

    /** 创建这条记录的用户账号编号。 */
    private Long creatorId;

    /** 记录创建时间。 */
    private LocalDateTime createdAt;

    /** 记录版本号，防止同时编辑时覆盖他人的修改。 */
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
