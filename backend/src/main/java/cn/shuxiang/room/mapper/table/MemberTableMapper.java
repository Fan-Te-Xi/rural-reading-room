package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Member;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/** 读者映射。借阅证号供柜台使用，表间关联使用不可变的读者编号。 */
public interface MemberTableMapper extends BaseMapper<Member> {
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

    /** 按姓名、借阅证号或电话检索读者，可按借阅证状态筛选。 */
    default Page<Row> members(Page<Row> page, String term, String state, LocalDate today) {
        var query =
                Wrappers.<Member>query()
                        .apply(
                                "(lower(m.name) like {0} escape '!' or lower(m.card_no) like {0}"
                                        + " escape '!' or m.phone like {0} escape '!')",
                                term)
                        .eq(!"all".equals(state), "m.active", "active".equals(state))
                        .orderByDesc("m.id");
        page.setRecords(withLoans(page, today, query));
        return page;
    }

    /** 根据读者编号查询档案和借阅情况。 */
    default Row detail(long id, LocalDate today) {
        return withLoans(null, today, Wrappers.<Member>query().eq("m.id", id)).stream()
                .findFirst()
                .orElse(null);
    }

    /** 统计读者当前未还和逾期的图书册数。 */
    List<Row> withLoans(
            Page<Row> page,
            @Param("today") LocalDate today,
            @Param(Constants.WRAPPER) QueryWrapper<Member> query);
}
