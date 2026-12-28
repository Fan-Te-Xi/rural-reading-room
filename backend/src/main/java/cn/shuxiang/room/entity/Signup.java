package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 活动报名与签到。对应 qinghe_library.signup 表的一行。 {@code @TableName} 告诉 MyBatis-Plus
 * 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("signup")
public class Signup {
    /** 活动报名记录编号，由数据库自动生成。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 报名参加的活动编号，对应 ReadingEvent 的 id。 */
    private Long eventId;

    /** 报名人的读者编号，同一位读者在同一场活动只能报名一次。 */
    private Long memberId;

    /** 读者报名参加活动的时间。 */
    private LocalDateTime registeredAt;

    /** 读者现场签到的时间，尚未签到时为空。 */
    private LocalDateTime checkedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public LocalDateTime getRegisteredAt() {
        return registeredAt;
    }

    public void setRegisteredAt(LocalDateTime registeredAt) {
        this.registeredAt = registeredAt;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(LocalDateTime checkedAt) {
        this.checkedAt = checkedAt;
    }
}
