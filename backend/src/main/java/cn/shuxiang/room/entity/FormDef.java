package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 表单定义实体，对应 form_def 表中的一行。 */
@TableName("form_def")
public class FormDef {
    /** 表单编号，由数据库自动生成。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 页面上显示的表单名称。 */
    private String name;

    /** 表单用途和填写说明。 */
    private String description;

    /** 表单中的问题、选项和填写规则，采用 JSON 格式。 */
    private String fieldsJson;

    /** 关联的审批模板编号，为空表示提交后无需审批。 */
    private Long flowId;

    /** 表单是否已发布，未发布时用户不能填报。 */
    private Boolean published;

    /** 表单版本号，用于判断填写期间表单是否发生变化。 */
    private Integer rev;

    /** 最近一次保存表单的时间。 */
    private LocalDateTime updatedAt;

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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFieldsJson() {
        return fieldsJson;
    }

    public void setFieldsJson(String fieldsJson) {
        this.fieldsJson = fieldsJson;
    }

    public Long getFlowId() {
        return flowId;
    }

    public void setFlowId(Long flowId) {
        this.flowId = flowId;
    }

    public Boolean getPublished() {
        return published;
    }

    public void setPublished(Boolean published) {
        this.published = published;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
