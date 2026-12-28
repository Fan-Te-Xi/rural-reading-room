package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 审批模板实体，对应 flow_template 表中的一行。 */
@TableName("flow_template")
public class FlowTemplate {
    /** 审批模板编号，由数据库自动生成。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 审批模板名称。 */
    private String name;

    /** 模板用途，EVENT 用于活动发布，FORM 用于表单填报。 */
    private String purpose;

    /** 按办理顺序保存的审批步骤和角色配置，采用 JSON 格式。 */
    private String nodes;

    /** 模板是否启用，停用后不能用它发起新申请。 */
    private Boolean enabled;

    /** 审批模板版本号，每次修改模板后加 1。 */
    private Integer rev;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getNodes() {
        return nodes;
    }

    public void setNodes(String nodes) {
        this.nodes = nodes;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }
}
