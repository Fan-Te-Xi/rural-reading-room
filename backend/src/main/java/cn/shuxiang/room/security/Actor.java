package cn.shuxiang.room.security;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.exception.Problem;

import java.util.*;

/** 登录身份。id 对应 app_user.id，memberId 才是借阅证所属的读者编号，两个编号不可互换。 */
public record Actor(
        long id,
        String username,
        String displayName,
        String roleCode,
        String roleLabel,
        Long memberId,
        Set<String> permissions) {
    public static final String QUERY =
            """
            select u.id,u.username,u.display_name,u.role_code,u.member_id,u.auth_version,
                   r.label as role_label,r.permissions
            from app_user u join app_role r on r.code=u.role_code
            left join member m on m.id=u.member_id
            where u.active=true and (u.member_id is null or m.active=true)
            """;

    /** 将账号与角色的联查结果映射为当前用户，把逗号分隔的权限代码还原为集合。 */
    public static Actor from(Row r) {
        return new Actor(
                r.id(),
                r.str("username"),
                r.str("displayName"),
                r.str("roleCode"),
                r.str("roleLabel"),
                r.optionalId("memberId"),
                Set.copyOf(Arrays.asList(r.str("permissions").split(","))));
    }

    /** 判断当前账号是否具有指定操作权限，例如 loan.edit 表示可以办理借还。 */
    public boolean can(String permission) {
        return permissions.contains(permission);
    }

    /** 读者自助操作只能使用会话绑定的借阅证，缺少绑定或 self 权限时返回 403。 */
    public long readerId() {
        Problem.allow(memberId != null && can("self"));
        return memberId;
    }
}
