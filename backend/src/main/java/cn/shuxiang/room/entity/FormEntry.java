package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 填报记录实体，对应 form_entry 表中的一行。 */
@TableName("form_entry")
public class FormEntry {
    /** 填报记录编号，每次提交都会生成一个新编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 本次填写的表单编号，对应 FormDef 的 id。 */
    private Long formId;

    /** 提交时的表单名称。 */
    private String formName;

    /** 提交时使用的表单版本号。 */
    private Integer formRev;

    /** 提交时的题目和选项，采用 JSON 格式，便于以后查看原表单。 */
    private String fieldsJson;

    /** 用户填写的答案，采用 JSON 格式。 */
    private String answersJson;

    /** 填报状态，包括已提交、审批中、已通过、已驳回和已撤回。 */
    private String state;

    /** 提交表单的用户账号编号。 */
    private Long creatorId;

    /** 提交表单的时间。 */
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
