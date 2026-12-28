package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Signup;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 报名映射。同一读者在同一场活动中只有一条报名，签到时给原记录补上时间。 */
public interface SignupMapper extends BaseMapper<Signup> {

    /** 只撤销未签到的报名。 */
    default int cancelSignup(long id, long memberId) {
        return delete(
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, memberId)
                        .isNull(Signup::getCheckedAt));
    }

    /** 重复点击时不能覆盖首次签到时间。 */
    default int checkIn(long id, long memberId, LocalDateTime now) {
        return update(
                Wrappers.<Signup>lambdaUpdate()
                        .set(Signup::getCheckedAt, now)
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, memberId)
                        .isNull(Signup::getCheckedAt));
    }

    /** 读者端只查自己的报名。 */
    default List<Signup> forReader(long memberId) {
        return selectList(
                Wrappers.<Signup>lambdaQuery()
                        .select(Signup::getEventId, Signup::getCheckedAt)
                        .eq(Signup::getMemberId, memberId));
    }

    /** 现场签到和导出需要同时显示姓名与证号。 */
    @Select(
            """
            select s.id,s.member_id,m.name,m.card_no,s.registered_at,s.checked_at
            from signup s join member m on m.id=s.member_id where s.event_id=#{id} order by s.id
            """)
    List<Row> signups(long id);

    /** 判断是否已有到场读者。 */
    default long attendedCount(long id) {
        return selectCount(
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .isNotNull(Signup::getCheckedAt));
    }
}
