package cn.shuxiang.room.security;

import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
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
    /** 将账号和角色组合成登录身份，只向前端提供必要的字段。 */
    public static Actor from(AppUser user, AppRole role) {
        return new Actor(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                role.getCode(),
                role.getLabel(),
                user.getMemberId(),
                Set.copyOf(Arrays.asList(role.getPermissions().split(","))));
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
