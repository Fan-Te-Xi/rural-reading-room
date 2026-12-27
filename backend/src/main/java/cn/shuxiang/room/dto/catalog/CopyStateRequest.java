package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.*;

import java.util.*;

/** 人工维护只允许在架、维修或注销。在借状态必须通过办理借阅产生。 */
public record CopyStateRequest(
        @NotBlank @Pattern(regexp = "AVAILABLE|REPAIR|RETIRED") String state) {}
