package cn.shuxiang.room.dto.form;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.Map;

/**
 * rev 是读者打开页面时的定义版本。answers 的键是字段代码，值统一由服务端按字段类型校验。
 *
 * @param rev 填表人打开表单时看到的版本号
 * @param answers 字段代码与答案的对应关系，提交时按字段定义逐项检查
 */
public record FormEntryRequest(@Positive int rev, @NotNull Map<String, String> answers) {}
