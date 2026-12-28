package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 审批实例实体，对应 flow_instance 表中的一行。 */
@TableName("flow_instance")
public class FlowInstance {
    /** 实例编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 流程模板编号。 */
    private Long templateId;

    /** 发起时的模板版本。 */
    private Integer templateRev;

    /** 流程名称快照。 */
    private String flowName;

    /** 待办标题。 */
    private String title;

    /** 业务类型，EVENT 活动或 FORM 表单。 */
    private String purpose;

    /** 关联活动或填报记录的编号。 */
    private Long objectId;

    /** 审批节点快照 JSON。 */
    private String nodes;

    /** 当前节点序号。 */
    private Integer stepNo;

    /** 当前受理角色代码。 */
    private String assignedRole;

    /** 审批中、已通过、已驳回或已撤回。 */
    private String state;

    /** 发起账号编号。 */
    private Long initiatorId;

    /** 发起时间。 */
    private LocalDateTime createdAt;

    /** 办结时间。 */
    private LocalDateTime finishedAt;

    /** 业务内容快照 JSON。 */
    private String payload;

    /** 当前节点是否允许发起人自审。 */
    private Boolean allowSelf;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public Integer getTemplateRev() {
        return templateRev;
    }

    public void setTemplateRev(Integer templateRev) {
        this.templateRev = templateRev;
    }

    public String getFlowName() {
        return flowName;
    }

    public void setFlowName(String flowName) {
        this.flowName = flowName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public Long getObjectId() {
        return objectId;
    }

    public void setObjectId(Long objectId) {
        this.objectId = objectId;
    }

    public String getNodes() {
        return nodes;
    }

    public void setNodes(String nodes) {
        this.nodes = nodes;
    }

    public Integer getStepNo() {
        return stepNo;
    }

    public void setStepNo(Integer stepNo) {
        this.stepNo = stepNo;
    }

    public String getAssignedRole() {
        return assignedRole;
    }

    public void setAssignedRole(String assignedRole) {
        this.assignedRole = assignedRole;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public Long getInitiatorId() {
        return initiatorId;
    }

    public void setInitiatorId(Long initiatorId) {
        this.initiatorId = initiatorId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public Boolean getAllowSelf() {
        return allowSelf;
    }

    public void setAllowSelf(Boolean allowSelf) {
        this.allowSelf = allowSelf;
    }
}
