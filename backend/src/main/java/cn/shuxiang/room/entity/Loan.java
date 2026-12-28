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
    /** 借阅单编号，每次借书都会生成一张新借阅单。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 借出的那册书的编号，归还后仍保留，方便查询借阅历史。 */
    private Long copyId;

    /** 借书人的读者编号，对应 Member 的 id。 */
    private Long memberId;

    /** 实际借出图书的时间。 */
    private LocalDateTime borrowedAt;

    /** 应还日期，续借成功后会顺延。 */
    private LocalDate dueDate;

    /** 这笔借阅已经续借的次数。 */
    private Integer renewed;

    /** 实际还书时间，尚未归还时为空。 */
    private LocalDateTime returnedAt;

    /** 办理借书的工作人员账号编号。 */
    private Long issuedBy;

    /** 办理还书的工作人员账号编号，尚未归还时为空。 */
    private Long receivedBy;

    /** 未归还时记录这册书的编号，防止重复借出，归还后清空。 */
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
