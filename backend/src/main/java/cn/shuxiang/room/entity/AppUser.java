package cn.shuxiang.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDateTime;

/** 系统账号实体，对应 app_user 表中的一行。 */
@TableName("app_user")
public class AppUser {
    /** 账号编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录名，唯一。 */
    private String username;

    /** 显示姓名。 */
    private String displayName;

    /** BCrypt 密码摘要。 */
    @JsonIgnore
    @TableField(select = false)
    private String passwordHash;

    /** 所属角色代码。 */
    private String roleCode;

    /** 绑定的读者编号，可为空且不可重复绑定。 */
    private Long memberId;

    /** 账号是否启用。 */
    private Boolean active;

    /** 凭据版本号，变更后旧会话失效。 */
    private Integer authVersion;

    /** 开户时间。 */
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public void setRoleCode(String roleCode) {
        this.roleCode = roleCode;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Integer getAuthVersion() {
        return authVersion;
    }

    public void setAuthVersion(Integer authVersion) {
        this.authVersion = authVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
