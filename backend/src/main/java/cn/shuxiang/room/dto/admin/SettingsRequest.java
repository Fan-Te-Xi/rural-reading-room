package cn.shuxiang.room.dto.admin;



import jakarta.validation.constraints.*;

import java.util.*;

/** loanDays 按自然日计算。loanLimit 限制同时在借册数，renewLimit 限制每笔续借次数。rev 用于识别旧页面。 */
public record SettingsRequest(
        @NotBlank @Size(max = 60) String roomName,
        @Min(1) @Max(365) int loanDays,
        @Min(1) @Max(50) int loanLimit,
        @Min(0) @Max(10) int renewLimit,
        boolean blockOverdue,
        @NotNull Integer rev) {}
