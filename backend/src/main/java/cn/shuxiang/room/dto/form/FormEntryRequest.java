package cn.shuxiang.room.dto.form;



import jakarta.validation.constraints.*;

import java.util.*;

/** rev 是读者打开页面时的定义版本。answers 的键是字段代码，值统一由服务端按字段类型校验。 */
public record FormEntryRequest(@Positive int rev, @NotNull Map<String, String> answers) {}
