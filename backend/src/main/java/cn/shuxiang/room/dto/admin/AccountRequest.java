package cn.shuxiang.room.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 创建或修改系统账号时提交的资料，密码只允许传入。
 *
 * @param username 用于登录的用户名，编辑时必须与原账号一致
 * @param displayName 在工作台和日志中显示的姓名
 * @param roleCode 角色代码，决定登录后能做哪些操作
 * @param memberId 读者档案的主键，仅给读者账号填写
 * @param active 关闭后该账号不能继续登录
 * @param password 新建时填写初始密码，编辑时留空表示保留原密码
 * @param rev 编辑时带回账号版本，防止两位管理员互相覆盖
 */
public record AccountRequest(
        // 用户名，用于登录。
        @NotNull @Pattern(regexp = "[a-zA-Z0-9_.-]{3,40}") String username,

        // 用户的显示名称。
        @NotBlank @Size(max = 40) String displayName,

        // 用户所属角色的代码。
        @NotBlank @Size(max = 32) String roleCode,

        // 绑定的读者编号，仅读者账号填写。
        Long memberId,

        // 账号是否启用。
        boolean active,

        // 账号密码，编辑时留空表示不修改。
        @Size(max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,

        // 账号版本号，用于防止覆盖他人的修改。
        Integer rev) {}
