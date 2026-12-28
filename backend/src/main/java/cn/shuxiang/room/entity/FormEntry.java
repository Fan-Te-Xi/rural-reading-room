package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 填报记录实体，对应 form_entry 表中的一行。 */
@TableName("form_entry")
public class FormEntry {
    /** 填报编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 表单编号。 */
    private Long formId;

    /** 提交时的表单名称。 */
    private String formName;

    /** 提交时的表单版本。 */
    private Integer formRev;

    /** 提交时的字段快照 JSON。 */
    private String fieldsJson;

    /** 填报答案 JSON。 */
    private String answersJson;

    /** 已提交、审批中、已通过、已驳回或已撤回。 */
    private String state;

    /** 填报账号编号。 */
    private Long creatorId;

    /** 提交时间。 */
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getFormId() {
        return formId;
    }

    public void setFormId(Long formId) {
        this.formId = formId;
    }

    public String getFormName() {
        return formName;
    }

    public void setFormName(String formName) {
        this.formName = formName;
    }

    public Integer getFormRev() {
        return formRev;
    }

    public void setFormRev(Integer formRev) {
        this.formRev = formRev;
    }

    public String getFieldsJson() {
        return fieldsJson;
    }

    public void setFieldsJson(String fieldsJson) {
        this.fieldsJson = fieldsJson;
    }

    public String getAnswersJson() {
        return answersJson;
    }

    public void setAnswersJson(String answersJson) {
        this.answersJson = answersJson;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public Long getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(Long creatorId) {
        this.creatorId = creatorId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
