package cn.shuxiang.room.security;

import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.exception.Problem;

import java.util.*;

/**
 * 当前登录身份，由账号和角色信息组合而成，供 Spring Security 检查权限。
 *
 * @param id 系统账号编号，用于记录谁执行了操作
 * @param username 登录使用的用户名
 * @param displayName 页面显示的姓名
 * @param roleCode 角色代码，用于匹配审批任务
 * @param roleLabel 角色的中文名称
 * @param memberId 读者档案编号，用于查询本人的借阅与报名记录
 * @param permissions 当前账号可执行的操作所对应的权限代码
 */
public record Actor(
        // 用户账号编号，对应 AppUser 的 id。
        long id,

        // 用户名，用于登录。
        String username,

        // 用户的显示名称，例如林馆长。
        String displayName,

        // 用户所属角色的代码，例如 ADMIN。
        String roleCode,

        // 页面显示的角色名称，例如管理员。
        String roleLabel,

        // 账号绑定的读者编号，对应 Member 的 id，未绑定时为空。
        Long memberId,

        // 当前用户拥有的权限代码集合，例如 loan.edit 表示可以办理借还。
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
