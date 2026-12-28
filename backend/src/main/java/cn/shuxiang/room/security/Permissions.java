package cn.shuxiang.room.security;

import cn.shuxiang.room.exception.Problem;

import java.util.*;

/** 角色授权目录。ALL 提供权限名称，REQUIRES 定义操作所需的配套权限，前后端共用同一份规则。 */
public final class Permissions {
    private Permissions() {}

    /** 权限代码与页面显示名称的对照表。 */
    public static final Map<String, String> ALL = new LinkedHashMap<>();

    static {
        ALL.put("board", "运营看板");
        ALL.put("book.read", "查询馆藏");
        ALL.put("book.edit", "维护书目与馆藏");
        ALL.put("member.read", "查询读者档案");
        ALL.put("member.edit", "维护读者档案");
        ALL.put("loan.read", "查询借阅记录");
        ALL.put("loan.edit", "办理借还与续借");
        ALL.put("event.read", "查看活动");
        ALL.put("event.edit", "策划活动与提审");
        ALL.put("event.attend", "报名管理与签到");
        ALL.put("form.read", "在线填表");
        ALL.put("form.edit", "设计表单与查阅全部填报");
        ALL.put("flow.review", "审批所属角色的任务");
        ALL.put("flow.edit", "设计流程与查阅全部流程");
        ALL.put("code.generate", "生成代码");
        ALL.put("report.export", "导出借阅与签到数据");
        ALL.put("admin.users", "账号与角色管理");
        ALL.put("admin.settings", "借阅规则与书屋设置");
        ALL.put("audit.read", "查阅操作日志");
    }

    /** 授予某项权限时必须同时授予的其他权限。 */
    public static final Map<String, List<String>> REQUIRES =
            Map.of(
                    "book.edit", List.of("book.read"),
                    "member.edit", List.of("member.read"),
                    "loan.edit", List.of("loan.read", "book.read", "member.read"),
                    "event.edit", List.of("event.read"),
                    "event.attend", List.of("event.read", "member.read"),
                    "form.edit", List.of("form.read"));

    /** 拒绝未知权限和不完整的依赖组合，排序后保存，从而使同一组权限具有稳定的存储顺序。 */
    public static String validate(Set<String> values) {
        Problem.check(
                values != null && !values.isEmpty() && ALL.keySet().containsAll(values), "权限内容有误");
        REQUIRES.forEach(
                (key, deps) -> {
                    if (values.contains(key))
                        for (String dep : deps)
                            Problem.check(
                                    values.contains(dep),
                                    ALL.get(key) + "需要先勾选“" + ALL.get(dep) + "”");
                });
        return String.join(",", new TreeSet<>(values));
    }
}
