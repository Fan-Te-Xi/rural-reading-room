package cn.shuxiang.room.dto.admin;



import jakarta.validation.constraints.*;

import java.util.*;

/** code 是稳定的角色代码，label 用于展示，permissions 存放权限代码，rev 用于防止相互覆盖。 */
public record RoleRequest(
        @NotNull @Pattern(regexp = "[A-Z][A-Z0-9_]{1,31}") String code,
        @NotBlank @Size(max = 40) String label,
        @NotEmpty Set<@NotBlank String> permissions,
        Integer rev) {}
