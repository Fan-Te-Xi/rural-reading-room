package cn.shuxiang.room.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * 创建或修改角色时提交的名称和权限。
 *
 * @param code 角色的固定代码，例如 LIBRARIAN
 * @param label 页面显示的名称，例如馆员
 * @param permissions 权限代码集合，例如 loan.edit 允许办理借还
 * @param rev 打开编辑页时读到的版本号
 */
public record RoleRequest(
        // 角色代码，例如 ADMIN。
        @NotNull @Pattern(regexp = "[A-Z][A-Z0-9_]{1,31}") String code,

        // 角色名称，例如管理员。
        @NotBlank @Size(max = 40) String label,

        // 角色拥有的权限代码集合。
        @NotEmpty Set<@NotBlank String> permissions,

        // 角色版本号。
        Integer rev) {}
