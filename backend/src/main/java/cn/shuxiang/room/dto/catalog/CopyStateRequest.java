package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 馆员手动修改单册图书的状态，借出操作由借阅接口处理。
 *
 * @param state AVAILABLE 表示在架，REPAIR 表示维修，RETIRED 表示注销。借出须走借阅接口
 */
public record CopyStateRequest(
        // 馆藏状态，可选在架、维修或注销。
        @NotBlank @Pattern(regexp = "AVAILABLE|REPAIR|RETIRED") String state) {}
