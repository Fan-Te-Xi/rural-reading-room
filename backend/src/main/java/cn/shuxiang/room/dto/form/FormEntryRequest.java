package cn.shuxiang.room.dto.form;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.Map;

/**
 * 填表人提交的答案和打开表单时的版本号。
 *
 * @param rev 填表人打开表单时看到的版本号
 * @param answers 字段代码与答案的对应关系，提交时按字段定义逐项检查
 */
public record FormEntryRequest(
        // 打开表单时的版本号。
        @Positive int rev,

        // 各个字段对应的填写内容。
        @NotNull Map<String, String> answers) {}
