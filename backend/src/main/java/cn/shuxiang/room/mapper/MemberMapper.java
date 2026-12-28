package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Member;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

/** 读者映射。借阅证号供柜台使用，表间关联使用不可变的读者编号。 */
public interface MemberMapper extends BaseMapper<Member> {

    String MEMBERS =
            """
        select m.*,(select count(*) from loan l where l.member_id=m.id and l.returned_at is null) as borrowed,
    (select count(*) from loan l where l.member_id=m.id and l.returned_at is null and l.due_date<#{today}) as overdue
from member m
""";

    /** 同时统计未归还和逾期数量。 */
    @Select(
            MEMBERS
                    + """
where (lower(m.name) like #{term} escape '!' or lower(m.card_no) like #{term} escape '!' or m.phone like #{term} escape '!')
and (#{state}='all' or (#{state}='active' and m.active=true) or (#{state}='disabled' and m.active=false))
order by m.id desc
""")
    Page<Row> members(Page<Row> page, String term, String state, LocalDate today);

    /** 返回一位读者的资料和借阅数量。 */
    @Select(MEMBERS + " where m.id=#{id}")
    Row detail(long id, LocalDate today);

    /** 先锁证再数借单，避免同一个人同时在两个窗口突破借阅上限。 */
    @Select("select * from member where card_no=#{cardNo} for update")
    Member lockMember(@Param("cardNo") String cardNo);

    /** 报名时锁定借阅证，避免同时停用。 */
    @Select("select active from member where id=#{id} for update")
    Boolean lockActive(long id);

    /** 修改证号不影响历史借单，借单仍然指向原来的 member_id。 */
    @Update(
            """
            update member set name=#{name},card_no=#{cardNo},phone=#{phone},village=#{village},
            active=#{active},rev=rev+1 where id=#{id} and rev=#{rev}
            """)
    int edit(Member member);

    /** 停用借阅证时同步作废关联账号的旧会话。 */
    @Update("update app_user set auth_version=auth_version+1 where member_id=#{memberId}")
    int invalidateSessions(long memberId);
}
