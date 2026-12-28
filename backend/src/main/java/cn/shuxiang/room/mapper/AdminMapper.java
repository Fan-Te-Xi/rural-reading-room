package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.GeneratedId;
import cn.shuxiang.room.common.Row;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/** 账号、角色与书屋配置的数据库映射。参数按名称绑定，由编译器保留方法参数名。 */
public interface AdminMapper {
    /** 更新借阅规则。 */
    @Update(
            """
update room_settings set room_name=#{roomName},loan_days=#{loanDays},loan_limit=#{loanLimit},renew_limit=#{renewLimit},block_overdue=#{blockOverdue},rev=rev+1
where id=1 and rev=#{rev}
""")
    int saveSettings(
            String roomName,
            Integer loanDays,
            Integer loanLimit,
            Integer renewLimit,
            boolean blockOverdue,
            Integer rev);

    /** 列出全部角色。 */
    @Select(
            """
            select * from app_role order by built_in desc,code
            """)
    List<Row> roles();

    /** 锁定管理员角色防止并发修改。 */
    @Select(
            """
            select code from app_role where code='ADMIN' for update
            """)
    Row lockAdmin();

    /** 建立角色。 */
    @Insert(
            """
            insert into app_role(code,label,permissions) values(#{code},#{label},#{permissions})
            """)
    int addRole(String code, String label, String permissions);

    /** 查询启用模板的审核节点。 */
    @Select(
            """
            select nodes from flow_template where enabled=true
            """)
    List<Row> enabledNodes();

    /** 按版本更新权限。 */
    @Update(
            """
update app_role set label=#{label},permissions=#{permissions},rev=rev+1 where code=#{code} and rev=#{rev}
""")
    int editRole(String label, String permissions, String code, Integer rev);

    /** 列出仍在流转的申请。 */
    @Select(
            """
            select initiator_id,step_no,nodes from flow_instance where state='PENDING'
            """)
    List<Row> pendingSteps();

    /** 查角色权限。 */
    @Select(
            """
            select permissions from app_role where code=#{code}
            """)
    Row permissions(String code);

    /** 统计可用审批人。 */
    @Select(
            """
select count(*) from app_user where role_code=#{role} and active=true and (#{allowSelf}=true or id<>#{initiatorId})
""")
    long reviewers(String role, boolean allowSelf, long initiatorId);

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

    /** 新建登录账号。 */
    @Insert(
            """
insert into app_user(username,display_name,role_code,member_id,password_hash,active,created_at)
values(#{username},#{displayName},#{roleCode},#{memberId},#{passwordHash},#{active},#{now})
""")
    @Options(useGeneratedKeys = true, keyColumn = "id", keyProperty = "key.id")
    int addUser(
            GeneratedId key,
            String username,
            String displayName,
            String roleCode,
            Long memberId,
            String passwordHash,
            boolean active,
            LocalDateTime now);

    /** 更新账号并作废旧会话。 */
    @Update(
            """
update app_user set display_name=#{displayName},role_code=#{roleCode},member_id=#{memberId},active=#{active},password_hash=coalesce(#{passwordHash},password_hash),
    auth_version=auth_version+1 where id=#{id} and auth_version=#{rev} and username=#{username}
""")
    int editUser(
            String displayName,
            String roleCode,
            Long memberId,
            boolean active,
            String passwordHash,
            long id,
            Integer rev,
            String username);

    /** 分页检索审计日志。 */
    @Select(
            """
select * from audit_log where lower(operation) like #{term} escape '!' or lower(actor_name) like #{term} escape '!'
or lower(target) like #{term} escape '!'
 order by id desc
""")
    Page<Row> logs(Page<Row> page, String term);

    /** 检查借阅证是否可用。 */
    @Select(
            """
            select active from member where id=#{id}
            """)
    Row memberStatus(long id);

    /** 查询角色。 */
    @Select(
            """
            select code from app_role where code=#{code}
            """)
    Row role(String code);
}
