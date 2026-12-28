package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 审批模板实体，对应 flow_template 表中的一行。 */
@TableName("flow_template")
public class FlowTemplate {
    /** 模板编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 模板名称。 */
    private String name;

    /** 用途，EVENT 活动或 FORM 表单。 */
    private String purpose;

    /** 顺序审批节点配置 JSON。 */
    private String nodes;

    /** 模板是否启用。 */
    private Boolean enabled;

    /** 模板版本号。 */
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
