package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 人工维护只允许在架、维修或注销。在借状态必须通过办理借阅产生。
 *
 * @param state AVAILABLE 表示在架，REPAIR 表示维修，RETIRED 表示注销。借出须走借阅接口
 */
public record CopyStateRequest(
        @NotBlank @Pattern(regexp = "AVAILABLE|REPAIR|RETIRED") String state) {}
