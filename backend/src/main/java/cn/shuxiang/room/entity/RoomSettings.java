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
    /** 书屋设置编号，系统只保存一套设置，编号固定为 1。 */
    @TableId(type = IdType.INPUT)
    private Integer id;

    /** 页面上显示的书屋名称。 */
    private String roomName;

    /** 每次借书的期限，单位为天，续借时也按这个天数顺延。 */
    private Integer loanDays;

    /** 每位读者同时可以借走的最大册数。 */
    private Integer loanLimit;

    /** 每张借阅单最多可以续借的次数。 */
    private Integer renewLimit;

    /** 读者有逾期未还的书时，是否禁止继续借书和续借。 */
    private Boolean blockOverdue;

    /** 书屋设置版本号，防止同时编辑时覆盖他人的修改。 */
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
