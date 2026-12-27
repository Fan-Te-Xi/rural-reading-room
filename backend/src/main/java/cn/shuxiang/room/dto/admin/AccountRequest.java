package cn.shuxiang.room.dto.admin;



import jakarta.validation.constraints.*;

import java.util.*;

/** 创建与修改账号共用的请求体。只有读者账号必须绑定有效的 memberId，其他角色留空。 */
public record AccountRequest(
        @NotNull @Pattern(regexp = "[a-zA-Z0-9_.-]{3,40}") String username,
        @NotBlank @Size(max = 40) String displayName,
        @NotBlank @Size(max = 32) String roleCode,
        Long memberId,
        boolean active,
        @Size(max = 72) String password,
        Integer rev) {}
