package cn.shuxiang.room;

import java.util.*;

public record Actor(long id, String username, String displayName, String roleCode, String roleLabel,
                    Long memberId, Set<String> permissions) {
    static final String QUERY = """
        select u.id,u.username,u.display_name,u.role_code,u.member_id,u.auth_version,
               r.label as role_label,r.permissions
        from app_user u join app_role r on r.code=u.role_code
        left join member m on m.id=u.member_id
        where u.active=true and (u.member_id is null or m.active=true)
        """;

    static Actor from(Row r) {
        return new Actor(r.id(), r.str("username"), r.str("displayName"), r.str("roleCode"),
            r.str("roleLabel"), r.optionalId("memberId"), Set.copyOf(Arrays.asList(r.str("permissions").split(","))));
    }
    public boolean can(String permission) { return permissions.contains(permission); }
    public long readerId() {
        Problem.allow(memberId != null && can("self"));
        return memberId;
    }
}
