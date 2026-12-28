package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;

/**
 * 读者与借阅证。对应 qinghe_library.member 表的一行。 {@code @TableName} 告诉 MyBatis-Plus
 * 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("member")
public class Member {
    /** 读者编号，换借阅证后仍用这个编号关联借阅记录。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 借阅证号，办理借还书时用它查找读者。 */
    private String cardNo;

    /** 读者姓名。 */
    private String name;

    /** 读者的联系电话。 */
    private String phone;

    /** 读者所在的村组或家庭住址。 */
    private String village;

    /** 借阅证是否有效，停用后不能再借书。 */
    private Boolean active;

    /** 首次办理借阅证的日期。 */
    private LocalDate joinedOn;

    /** 读者资料版本号，防止同时编辑时覆盖他人的修改。 */
    private Integer rev;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCardNo() {
        return cardNo;
    }

    public void setCardNo(String cardNo) {
        this.cardNo = cardNo;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDate getJoinedOn() {
        return joinedOn;
    }

    public void setJoinedOn(LocalDate joinedOn) {
        this.joinedOn = joinedOn;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }
}
