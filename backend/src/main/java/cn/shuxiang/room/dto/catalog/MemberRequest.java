package cn.shuxiang.room.dto.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 新办借阅证或修改读者资料时提交的信息。
 *
 * @param cardNo 印在借阅证上的唯一证号，例如 QH0002
 * @param name 读者姓名，允许重名，核对时以证号为准
 * @param phone 联系电话，可留空
 * @param village 读者所在村组，可留空
 * @param active 借阅证是否可用，停用不会删除以往借阅记录
 * @param rev 编辑时提交页面打开时的版本号
 */
public record MemberRequest(
        // 借阅证号。
        @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{2,32}") String cardNo,

        // 读者姓名。
        @NotBlank @Size(max = 40) String name,

        // 读者联系电话。
        @Pattern(regexp = "[0-9+ ()-]{0,24}") String phone,

        // 读者所在村组或住址。
        @Size(max = 60) String village,

        // 借阅证是否有效。
        @NotNull Boolean active,

        // 读者资料的版本号。
        Integer rev) {}
