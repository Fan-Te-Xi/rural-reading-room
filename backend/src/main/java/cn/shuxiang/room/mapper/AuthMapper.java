package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.security.Actor;

import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 登录与密码的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface AuthMapper {
    /** 检查安装记录。 */
    @Select(
            """
            select count(*) from install_info where id=1
            """)
    long installationCount();

    /** 联查账号与权限供登录校验。 */
    @Select(
            """
select u.password_hash,u.id,u.username,u.display_name,u.role_code,u.member_id,u.auth_version,
                   r.label as role_label,r.permissions
            from app_user u join app_role r on r.code=u.role_code
            left join member m on m.id=u.member_id
            where u.active=true and (u.member_id is null or m.active=true)
             and u.username=#{username}
""")
    Row login(String username);

    /** 改密前锁定账号。 */
    @Select(
            """
            select password_hash from app_user where id=#{id} for update
            """)
    Row lockPassword(long id);

    /** 更新密码并作废旧会话。 */
    @Update(
            """
update app_user set password_hash=#{passwordHash},auth_version=auth_version+1 where id=#{id}
""")
    int changePassword(String passwordHash, long id);

    /** 登录后每次请求都核对账号状态和版本，已失效的旧会话无法继续使用。 */
    @Select(Actor.QUERY + " and u.id=#{id} and u.auth_version=#{version}")
    Row session(long id, long version);
}
