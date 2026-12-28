package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 审批实例实体，对应 flow_instance 表中的一行。 */
@TableName("flow_instance")
public class FlowInstance {
    /** 审批申请编号，每次发起申请都会生成一个新编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 本次申请使用的审批模板编号。 */
    private Long templateId;

    /** 发起申请时使用的模板版本号。 */
    private Integer templateRev;

    /** 发起申请时的流程名称，模板改名后仍保留原名称。 */
    private String flowName;

    /** 待办列表中显示的申请标题。 */
    private String title;

    /** 申请类型，EVENT 表示活动发布，FORM 表示表单填报。 */
    private String purpose;

    /** 关联的业务编号，活动申请对应活动编号，表单申请对应填报记录编号。 */
    private Long objectId;

    /** 发起申请时保存的审批步骤和顺序，采用 JSON 格式。 */
    private String nodes;

    /** 当前审批到第几步，从 1 开始计数。 */
    private Integer stepNo;

    /** 当前负责审批的角色代码，流程结束后为空。 */
    private String assignedRole;

    /** 申请状态，包括审批中、已通过、已驳回和已撤回。 */
    private String state;

    /** 发起申请的用户账号编号。 */
    private Long initiatorId;

    /** 发起审批申请的时间。 */
    private LocalDateTime createdAt;

    /** 流程结束时间，尚未办结时为空。 */
    private LocalDateTime finishedAt;

    /** 发起申请时保存的业务内容，供审批人查看，采用 JSON 格式。 */
    private String payload;

    /** 当前步骤是否允许申请人审批自己的申请。 */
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
