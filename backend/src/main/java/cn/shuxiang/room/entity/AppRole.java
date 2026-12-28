package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 角色实体，对应 app_role 表中的一行。 */
@TableName("app_role")
public class AppRole {
    /** 角色代码。 */
    @TableId(type = IdType.INPUT)
    private String code;

    /** 角色名称。 */
    private String label;

    /** 权限代码列表，逗号分隔。 */
    private String permissions;

    /** 是否为内置角色。 */
    private Boolean builtIn;

    /** 并发修改版本号。 */
    private Integer rev;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getPermissions() {
        return permissions;
    }

    public void setPermissions(String permissions) {
        this.permissions = permissions;
    }

    public Boolean getBuiltIn() {
        return builtIn;
    }

    public void setBuiltIn(Boolean builtIn) {
        this.builtIn = builtIn;
    }

    public Integer getRev() {
        return rev;
    }

    public void setRev(Integer rev) {
        this.rev = rev;
    }
}
