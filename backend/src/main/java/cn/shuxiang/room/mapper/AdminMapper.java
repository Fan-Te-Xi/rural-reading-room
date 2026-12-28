package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;

/** 账号、角色与书屋配置的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface AdminMapper {
    /** 分页检索用户。 */
    @Select(
            """
select u.id,u.username,u.display_name,u.active,u.role_code,r.label as role_label,u.member_id,
    u.auth_version as rev,u.created_at,m.name as member_name,m.card_no
from app_user u join app_role r on u.role_code=r.code left join member m on m.id=u.member_id
where lower(u.username) like #{term} escape '!' or lower(u.display_name) like #{term} escape '!'
 order by u.id
""")
    Page<Row> users(Page<Row> page, String term);

    /** 分页检索审计日志。 */
    @Select(
            """
select * from audit_log where lower(operation) like #{term} escape '!' or lower(actor_name) like #{term} escape '!'
or lower(target) like #{term} escape '!'
 order by id desc
""")
    Page<Row> logs(Page<Row> page, String term);
}
