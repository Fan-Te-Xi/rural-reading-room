package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 阅读活动。对应 qinghe_library.reading_event 表的一行。 {@code @TableName} 告诉 MyBatis-Plus
 * 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("reading_event")
public class ReadingEvent {
    /** 活动编号，主键。 */
    // 数据库自动分配主键，insert 成功后会把新编号写回 id。
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 活动标题。 */
    private String title;

    /** 活动类别。 */
    private String kind;

    /** 活动地点。 */
    private String location;

    /** 主持人或负责人。 */
    private String host;

    /** 开始时间。 */
    private LocalDateTime startsAt;

    /** 结束时间。 */
    private LocalDateTime endsAt;

    /** 人数上限。 */
    private Integer capacity;

    /** 活动说明。 */
    private String description;

    /** 草稿、待审、已发布、已驳回、已取消或已结束。 */
    private String state;

    /** 创建账号编号，关联 app_user。 */
    private Long creatorId;

    /** 并发修改版本号。 */
    private Integer rev;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public LocalDateTime getStartsAt() {
        return startsAt;
    }

    public void setStartsAt(LocalDateTime startsAt) {
        this.startsAt = startsAt;
    }

    public LocalDateTime getEndsAt() {
        return endsAt;
    }

    public void setEndsAt(LocalDateTime endsAt) {
        this.endsAt = endsAt;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public Long getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(Long creatorId) {
        this.creatorId = creatorId;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }
}
