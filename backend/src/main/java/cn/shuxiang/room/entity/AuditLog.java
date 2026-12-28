package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 操作日志实体，对应 audit_log 表中的一行。 */
@TableName("audit_log")
public class AuditLog {
    /** 操作日志编号，由数据库自动生成。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 执行操作的用户账号编号。 */
    private Long actorId;

    /** 操作当时显示的用户姓名。 */
    private String actorName;

    /** 操作名称，例如登录、借书或还书。 */
    private String operation;

    /** 被操作的对象，例如书名或借阅单号。 */
    private String target;

    /** 记录这次操作的时间。 */
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getActorId() {
        return actorId;
    }

    public void setActorId(Long actorId) {
        this.actorId = actorId;
    }

    public String getActorName() {
        return actorName;
    }

    public void setActorName(String actorName) {
        this.actorName = actorName;
    }

    public String getOperation() {
        return operation;
    }

    public void setOperation(String operation) {
        this.operation = operation;
    }

    public String getTarget() {
        return target;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
