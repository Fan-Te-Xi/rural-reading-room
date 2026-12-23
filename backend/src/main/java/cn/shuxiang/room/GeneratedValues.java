package cn.shuxiang.room;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public final class GeneratedValues {
    private GeneratedValues() {}

    public static List<Object> bind(List<FormSchema.Field> fields, Map<String,String> input) {
        var answers = FormSchema.answers(fields,input);
        var result = new ArrayList<>();
        for (var field: fields) {
            String s=answers.get(field.key());
            result.add(s.isEmpty()?null:switch(field.type()) {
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
