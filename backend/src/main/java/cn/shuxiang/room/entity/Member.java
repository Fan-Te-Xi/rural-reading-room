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
    /** 读者编号，主键。 */
    // 数据库自动分配主键，insert 成功后会把新编号写回 id。
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 借阅证号，唯一。 */
    private String cardNo;

    /** 读者姓名。 */
    private String name;

    /** 联系电话。 */
    private String phone;

    /** 村组或住址。 */
    private String village;

    /** 借阅证是否有效。 */
    private Boolean active;

    /** 办证日期。 */
    private LocalDate joinedOn;

    /** 并发修改版本号。 */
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
