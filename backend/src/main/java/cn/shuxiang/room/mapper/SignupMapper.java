package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Signup;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/** 报名映射。同一读者在同一场活动中只有一条报名，签到时给原记录补上时间。 */
public interface SignupMapper extends BaseMapper<Signup> {

    /** 只撤销未签到的报名。 */
    @Delete(
            "delete from signup where event_id=#{id} and member_id=#{memberId} and checked_at is"
                    + " null")
    int cancelSignup(long id, long memberId);

    /** 重复点击时不能覆盖首次签到时间。 */
    @Update(
            "update signup set checked_at=#{now} where event_id=#{id} and member_id=#{memberId} and"
                    + " checked_at is null")
    int checkIn(long id, long memberId, LocalDateTime now);

    /** 读者端只查自己的报名。 */
    @Select("select event_id,checked_at from signup where member_id=#{memberId}")
    List<Row> forReader(long memberId);

    /** 现场签到和导出需要同时显示姓名与证号。 */
    @Select(
            """
            select s.id,s.member_id,m.name,m.card_no,s.registered_at,s.checked_at
            from signup s join member m on m.id=s.member_id where s.event_id=#{id} order by s.id
            """)
    List<Row> signups(long id);

    /** 判断是否已有到场读者。 */
    @Select("select count(*) from signup where event_id=#{id} and checked_at is not null")
    long attendedCount(long id);
}
