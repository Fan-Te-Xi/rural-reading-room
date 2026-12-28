package cn.shuxiang.room.dto.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 创建与修改账号共用的请求体。只有读者账号必须绑定有效的 memberId，其他角色留空。 WRITE_ONLY 表示 JSON 可以传入密码，但把对象转回 JSON 时会跳过密码字段。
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
        @NotNull @Pattern(regexp = "[a-zA-Z0-9_.-]{3,40}") String username,
        @NotBlank @Size(max = 40) String displayName,
        @NotBlank @Size(max = 32) String roleCode,
        Long memberId,
        boolean active,
        @Size(max = 72) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
        Integer rev) {}
