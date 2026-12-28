package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.ReadingEvent;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/** 活动映射。报名、签到人数从 signup 实时统计。 */
public interface ReadingEventMapper extends BaseMapper<ReadingEvent> {

    String DETAILS =
            """
        select e.*,(select count(*) from signup s where s.event_id=e.id) as registered,
    (select count(*) from signup s where s.event_id=e.id and s.checked_at is not null) as attended
from reading_event e
""";

    /** 先锁活动，再检查剩余名额。 */
    @Select("select * from reading_event where id=#{id} for update")
    ReadingEvent lock(long id);

    /** 返回一场活动的资料与参与情况。 */
    @Select(DETAILS + " where e.id=#{id}")
    Row detail(long id);

    /** 读者只能看公开场次。查我的活动时还要核对报名记录。 */
    @Select(
            "<script>"
                    + DETAILS
                    + """
where (lower(e.title) like #{term} escape '!' or lower(e.location) like #{term} escape '!'
    or lower(e.kind) like #{term} escape '!')
<if test="!canEdit"> and e.state in ('PUBLISHED','FINISHED','CANCELLED') </if>
<if test="readerId != null">
  and exists(select 1 from signup s where s.event_id=e.id and s.member_id=#{readerId})
</if>
<choose>
  <when test="state == 'upcoming'"> and e.state='PUBLISHED' and e.ends_at > #{now} order by e.starts_at,e.id </when>
  <otherwise>
    <if test="state != 'all'"> and e.state=#{state} </if>
    order by e.id desc
  </otherwise>
</choose>
</script>
""")
    Page<Row> events(
            Page<Row> page,
            String term,
            String state,
            boolean canEdit,
            Long readerId,
            LocalDateTime now);

    /** 修改被驳回的申请后，回到草稿等待重新提交。 */
    @Update(
            """
update reading_event set title=#{title},kind=#{kind},location=#{location},host=#{host},
starts_at=#{startsAt},ends_at=#{endsAt},capacity=#{capacity},description=#{description},
state='DRAFT',rev=rev+1 where id=#{id} and rev=#{rev} and state in ('DRAFT','REJECTED')
""")
    int edit(ReadingEvent event);

    /** 旧版本不能送审。 */
    @Update(
            "update reading_event set state='PENDING',rev=rev+1 where id=#{id} and rev=#{rev} and"
                    + " state in ('DRAFT','REJECTED')")
    int submit(long id, int rev);

    /** 结束场次后依然保留名单。 */
    @Update(
            "update reading_event set state='FINISHED',rev=rev+1 where id=#{id} and"
                    + " state='PUBLISHED'")
    int finish(long id);

    /** 取消前由服务层检查是否已有签到记录。 */
    @Update(
            "update reading_event set state='CANCELLED',rev=rev+1 where id=#{id} and state in"
                    + " ('PUBLISHED','DRAFT','REJECTED')")
    int cancel(long id);
}
