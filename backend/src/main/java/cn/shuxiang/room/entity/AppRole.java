package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 角色实体，对应 app_role 表中的一行。 */
@TableName("app_role")
public class AppRole {
    /** 角色代码，用来区分不同角色，例如 ADMIN 表示管理员。 */
    @TableId(type = IdType.INPUT)
    private String code;

    /** 角色名称，例如管理员或馆员。 */
    private String label;

    /** 角色拥有的权限代码，多个权限用逗号分隔。 */
    private String permissions;

    /** 是否为系统预先创建的角色。 */
    private Boolean builtIn;

    /** 角色版本号，防止同时编辑时覆盖他人的修改。 */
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
