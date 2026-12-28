package cn.shuxiang.room.common;

import static cn.shuxiang.room.exception.Problem.check;

import cn.shuxiang.room.dto.form.FormFieldDTO;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.*;

/** 在线表单和代码生成器共用的字段规则。先验证定义，再依据可信定义逐项解释用户提交的值。 */
public final class FormSchema {
    private FormSchema() {}

    /** 表单允许使用的字段类型，例如文本、日期和下拉框。 */
    private static final Set<String> TYPES =
            Set.of("text", "textarea", "integer", "decimal", "date", "select", "checkbox");

    /** 不能用作表单字段代码的保留名称。 */
    private static final Set<String> RESERVED =
            Set.of(
                    "id",
                    "rev",
                    "constructor",
                    "prototype",
                    "tostring",
                    "valueof",
                    "class",
                    "createdat",
                    "updatedat",
                    "creatorid",
                    "createdby",
                    "state",
                    "hasownproperty");

    /** 限制字段数量、名称、类型和选项。拒绝重复键和保留名称，避免两个控件把答案写到同一个键。 */
    public static List<FormFieldDTO> validate(List<FormFieldDTO> fields) {
        check(fields != null && !fields.isEmpty() && fields.size() <= 30, "每个表单请设置 1 至 30 个字段");
        var keys = new HashSet<String>();
        var normalized = new ArrayList<FormFieldDTO>();
        for (FormFieldDTO f : fields) {
            check(
                    f != null && f.key() != null && f.key().matches("[a-z][A-Za-z0-9]{0,29}"),
                    "字段名须以小写字母开头，仅含字母和数字，最多 30 位");
            // 忽略大小写检查重复键，保留原始大小写供前端取值。
            String key = f.key().toLowerCase(Locale.ROOT);
            check(!RESERVED.contains(key) && keys.add(key), "字段名重复或被保留：" + f.key());
            check(validLabel(f.label()), "字段标题需要 1 至 40 个可见字符");
            check(f.type() != null && TYPES.contains(f.type()), "未知字段类型");
            var options = new LinkedHashSet<String>();
            if (f.type().equals("select")) {
                check(
                        f.options() != null && f.options().size() >= 2 && f.options().size() <= 30,
                        "单选题需要 2 至 30 个选项");
                for (String o : f.options())
                    check(validLabel(o) && options.add(o.strip()), "选项不能为空、重复或超过 40 个字符");
            }
            normalized.add(
                    new FormFieldDTO(
                            f.key(),
                            f.label().strip(),
                            f.type(),
                            f.required(),
                            List.copyOf(options)));
        }
        return normalized;
    }

    /** 约束展示文字的长度和可见字符，防止标签中混入不适合显示的控制字符。 */
    private static boolean validLabel(String label) {
        return label != null
                && !label.isBlank()
                && label.length() <= 40
                && label.chars().noneMatch(Character::isISOControl);
    }

    /** 核对允许的键、必填项、数字精度、日期及选项范围，按定义顺序返回规范化答案。 */
    public static Map<String, String> answers(
            List<FormFieldDTO> fields, Map<String, String> input) {
        check(input != null, "请填写表单");
        var clean = new LinkedHashMap<String, String>();
        for (FormFieldDTO f : fields) {
            String s = Objects.toString(input.get(f.key()), "").strip();
            String label = "“" + f.label() + "”";
            check(
                    !f.required()
                            || (!s.isEmpty() && (!"checkbox".equals(f.type()) || "true".equals(s))),
                    label + "为必填项");
            if (!s.isEmpty()) {
                boolean valid =
                        switch (f.type()) {
                            case "text" -> s.length() <= 200;
                            case "textarea" -> s.length() <= 3000;
                            case "integer" -> s.matches("-?\\d{1,12}");
                            case "decimal" -> s.matches("-?\\d{1,12}(\\.\\d{1,4})?");
                            case "select" -> f.options().contains(s);
                            case "date" -> {
                                try {
                                    LocalDate.parse(s);
                                    yield s.matches("\\d{4}-\\d{2}-\\d{2}")
                                            && !s.startsWith("0000");
                                } catch (DateTimeException e) {
                                    yield false;
                                }
                            }
                            case "checkbox" -> s.equals("true") || s.equals("false");
                            default -> false;
                        };
                check(valid, label + "的格式或长度不正确");
            }
            clean.put(f.key(), s);
        }
        check(clean.keySet().containsAll(input.keySet()), "包含已移除或未知字段，请刷新后再填");
        return clean;
    }
}
