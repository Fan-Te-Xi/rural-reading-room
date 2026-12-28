package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 借阅与归还记录。对应 qinghe_library.loan 表的一行。 {@code @TableName} 告诉 MyBatis-Plus 本类对应哪张表，字段名按驼峰规则映射到下划线列名。
 */
@TableName("loan")
public class Loan {
    /** 借阅单编号，主键。 */
    // 数据库自动分配主键，insert 成功后会把新编号写回 id。
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 馆藏复本编号，关联 copy。 */
    private Long copyId;

    /** 借书人编号，关联 member。 */
    private Long memberId;

    /** 借出时间。 */
    private LocalDateTime borrowedAt;

    /** 当前应还日期。 */
    private LocalDate dueDate;

    /** 已续借次数。 */
    private Integer renewed;

    /** 归还时间，未归还时为空。 */
    private LocalDateTime returnedAt;

    /** 借出经办账号编号，关联 app_user。 */
    private Long issuedBy;

    /** 归还经办账号编号，关联 app_user。 */
    private Long receivedBy;

    /** 在借复本唯一键，归还后置空，关联 copy。 */
    private Long openCopyId;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCopyId() {
        return copyId;
    }

    public void setCopyId(Long copyId) {
        this.copyId = copyId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public LocalDateTime getBorrowedAt() {
        return borrowedAt;
    }

    public void setBorrowedAt(LocalDateTime borrowedAt) {
        this.borrowedAt = borrowedAt;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public Integer getRenewed() {
        return renewed;
    }

    public void setRenewed(Integer renewed) {
        this.renewed = renewed;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public void setReturnedAt(LocalDateTime returnedAt) {
        this.returnedAt = returnedAt;
    }

    public Long getIssuedBy() {
        return issuedBy;
    }

    public void setIssuedBy(Long issuedBy) {
        this.issuedBy = issuedBy;
    }

    public Long getReceivedBy() {
        return receivedBy;
    }

    public void setReceivedBy(Long receivedBy) {
        this.receivedBy = receivedBy;
    }

    public Long getOpenCopyId() {
        return openCopyId;
    }

    public void setOpenCopyId(Long openCopyId) {
        this.openCopyId = openCopyId;
    }
}
