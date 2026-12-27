package cn.shuxiang.room.entity;

import java.time.LocalDateTime;

/**
 * 系统账号。对应 qinghe_library.app_user 表的一行。
 *
 * @param id 账号编号，主键
 * @param username 登录名，唯一
 * @param displayName 显示姓名
 * @param passwordHash BCrypt 密码摘要
 * @param roleCode 所属角色代码，关联 app_role
 * @param memberId 绑定的读者编号，可为空且不可重复绑定，关联 member
 * @param active 账号是否启用
 * @param authVersion 凭据版本号，变更后旧会话失效
 * @param createdAt 开户时间
 */
public record AppUser(
        Long id,
        String username,
        String displayName,
        @com.fasterxml.jackson.annotation.JsonIgnore String passwordHash,
        String roleCode,
        Long memberId,
        Boolean active,
        Integer authVersion,
        LocalDateTime createdAt) {
    @Override
    public String toString() {
        return "AppUser[id=" + id + "]";
    }
}
