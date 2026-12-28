package cn.shuxiang.room.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * code 是稳定的角色代码，label 用于展示，permissions 存放权限代码，rev 用于防止相互覆盖。
 *
 * @param code 角色的固定代码，例如 LIBRARIAN
 * @param label 页面显示的名称，例如馆员
 * @param permissions 权限代码集合，例如 loan.edit 允许办理借还
 * @param rev 打开编辑页时读到的版本号
 */
public record RoleRequest(
        @NotNull @Pattern(regexp = "[A-Z][A-Z0-9_]{1,31}") String code,
        @NotBlank @Size(max = 40) String label,
        @NotEmpty Set<@NotBlank String> permissions,
        Integer rev) {}
