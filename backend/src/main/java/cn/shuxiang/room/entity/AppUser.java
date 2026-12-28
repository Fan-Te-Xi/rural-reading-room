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
    /** 用户账号编号，由数据库自动生成。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户名，用于登录，不能重复。 */
    private String username;

    /** 用户的显示名称，登录后显示在页面上。 */
    private String displayName;

    /** 使用 BCrypt 生成的密码摘要，用于核对登录密码。 */
    @JsonIgnore
    @TableField(select = false)
    private String passwordHash;

    /** 用户所属角色的代码，对应 AppRole 的 code。 */
    private String roleCode;

    /** 账号绑定的读者编号，未绑定借阅证时为空。 */
    private Long memberId;

    /** 账号是否启用，停用后无法登录。 */
    private Boolean active;

    /** 登录验证版本号，版本变化后原来的登录会话失效。 */
    private Integer authVersion;

    /** 账号创建时间。 */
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
