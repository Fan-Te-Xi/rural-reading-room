package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Member;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

/** 读者映射。借阅证号供柜台使用，表间关联使用不可变的读者编号。 */
public interface MemberMapper extends BaseMapper<Member> {

    /** 查询读者资料、未还册数和逾期册数的 SQL。 */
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
    default Member lockMember(String cardNo) {
        return selectOne(
                Wrappers.<Member>lambdaQuery().eq(Member::getCardNo, cardNo).last("FOR UPDATE"));
    }

    /** 报名时锁定借阅证，避免同时停用。 */
    default Boolean lockActive(long id) {
        Member reader =
                selectOne(
                        Wrappers.<Member>lambdaQuery()
                                .select(Member::getActive)
                                .eq(Member::getId, id)
                                .last("FOR UPDATE"));
        return reader == null ? null : reader.getActive();
    }

    /** 修改证号不影响历史借单，借单仍然指向原来的 member_id。 */
    default int edit(Member member) {
        return update(
                Wrappers.<Member>lambdaUpdate()
                        .set(Member::getName, member.getName())
                        .set(Member::getCardNo, member.getCardNo())
                        .set(Member::getPhone, member.getPhone())
                        .set(Member::getVillage, member.getVillage())
                        .set(Member::getActive, member.getActive())
                        .setIncrBy(Member::getRev, 1)
                        .eq(Member::getId, member.getId())
                        .eq(Member::getRev, member.getRev()));
    }
}
