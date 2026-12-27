package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.*;

import java.util.*;

/** cardNo 是印在借阅证上的业务编号，和数据库内部主键 id 分开使用。 */
public record MemberRequest(
        @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{2,32}") String cardNo,
        @NotBlank @Size(max = 40) String name,
        @Pattern(regexp = "[0-9+ ()-]{0,24}") String phone,
        @Size(max = 60) String village,
        @NotNull Boolean active,
        Integer rev) {}
