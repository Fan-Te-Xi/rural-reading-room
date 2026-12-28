package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 书屋设置与借阅规则。对应 qinghe_library.room_settings 表的一行。 {@code @TableName} 告诉 MyBatis-Plus
 * 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("room_settings")
public class RoomSettings {
    /** 单例编号，固定为 1，主键。 */
    // 书屋的配置固定使用编号 1。
    @TableId(type = IdType.INPUT)
    private Integer id;

    /** 书屋名称。 */
    private String roomName;

    /** 每次借阅天数。 */
    private Integer loanDays;

    /** 每人同时在借册数上限。 */
    private Integer loanLimit;

    /** 每笔借阅可续借次数。 */
    private Integer renewLimit;

    /** 存在逾期时是否禁止新借。 */
    private Boolean blockOverdue;

    /** 并发修改版本号。 */
    private Integer rev;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getRoomName() {
        return roomName;
    }

    public void setRoomName(String roomName) {
        this.roomName = roomName;
    }

    public Integer getLoanDays() {
        return loanDays;
    }

    public void setLoanDays(Integer loanDays) {
        this.loanDays = loanDays;
    }

    public Integer getLoanLimit() {
        return loanLimit;
    }

    public void setLoanLimit(Integer loanLimit) {
        this.loanLimit = loanLimit;
    }

    public Integer getRenewLimit() {
        return renewLimit;
    }

    public void setRenewLimit(Integer renewLimit) {
        this.renewLimit = renewLimit;
    }

    public Boolean getBlockOverdue() {
        return blockOverdue;
    }

    public void setBlockOverdue(Boolean blockOverdue) {
        this.blockOverdue = blockOverdue;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }
}
