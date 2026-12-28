package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 审批历史实体，对应 flow_history 表中的一行。 */
@TableName("flow_history")
public class FlowHistory {
    /** 审批操作记录编号，每次办理都会生成一条记录。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 本次操作所属的审批申请编号，对应 FlowInstance 的 id。 */
    private Long instanceId;

    /** 办理步骤序号，0 表示发起申请，1 表示第一步审批。 */
    private Integer stepNo;

    /** 本次办理的审批步骤名称。 */
    private String nodeName;

    /** 本次办理的动作，例如发起、通过、驳回或撤回。 */
    private String action;

    /** 办理这一步的用户账号编号。 */
    private Long actorId;

    /** 办理人填写的意见，例如驳回原因。 */
    private String commentText;

    /** 本次操作的时间。 */
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(Long instanceId) {
        this.instanceId = instanceId;
    }

    public Integer getStepNo() {
        return stepNo;
    }

    public void setStepNo(Integer stepNo) {
        this.stepNo = stepNo;
    }

    public String getNodeName() {
        return nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Long getActorId() {
        return actorId;
    }

    public void setActorId(Long actorId) {
        this.actorId = actorId;
    }

    public String getCommentText() {
        return commentText;
    }

    public void setCommentText(String commentText) {
        this.commentText = commentText;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
