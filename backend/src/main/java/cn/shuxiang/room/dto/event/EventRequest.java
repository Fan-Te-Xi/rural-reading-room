package cn.shuxiang.room.dto.event;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.*;

/** startsAt、endsAt 是书屋当地时间，capacity 为可报名人数，rev 表示编辑时加载的版本。 */
public record EventRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 30) String kind,
        @NotBlank @Size(max = 80) String location,
        @NotBlank @Size(max = 40) String host,
        @NotNull LocalDateTime startsAt,
        @NotNull LocalDateTime endsAt,
        @Min(1) @Max(10000) int capacity,
        @Size(max = 3000) String description,
        Integer rev) {}
