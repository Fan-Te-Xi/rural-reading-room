package cn.shuxiang.room.common;

import cn.shuxiang.room.dto.form.FormFieldDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** 生成模块与 Mapper 之间的类型转换。校验规则与在线表单保持一致。 */
public final class GeneratedValues {
    private GeneratedValues() {}

    /** 按字段顺序生成 SQL 占位符对应的 Java 参数。整数、小数、布尔值与日期使用各自的类型。 */
    public static List<Object> bind(List<FormFieldDTO> fields, Map<String, String> input) {
        var answers = FormSchema.answers(fields, input);
        var result = new ArrayList<>();
        for (var field : fields) {
            String s = answers.get(field.key());
            result.add(
                    s.isEmpty()
                            ? null
                            : switch (field.type()) {
                                case "integer" -> Long.valueOf(s);
                                case "decimal" -> new BigDecimal(s);
                                case "date" -> LocalDate.parse(s);
                                case "checkbox" -> Boolean.valueOf(s);
                                default -> s;
                            });
        }
        return result;
    }
}
