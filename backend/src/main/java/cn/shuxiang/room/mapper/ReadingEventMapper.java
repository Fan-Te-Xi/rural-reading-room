package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.ReadingEvent;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/** 活动映射。报名、签到人数从 signup 实时统计。 */
public interface ReadingEventMapper extends BaseMapper<ReadingEvent> {

    /** 查询阅读活动及其报名人数和签到人数的 SQL。 */
    String DETAILS =
            """
        select e.*,(select count(*) from signup s where s.event_id=e.id) as registered,
    (select count(*) from signup s where s.event_id=e.id and s.checked_at is not null) as attended
from reading_event e
""";

    /** 先锁活动，再检查剩余名额。 */
    default ReadingEvent lock(long id) {
        return selectOne(
                Wrappers.<ReadingEvent>lambdaQuery()
                        .eq(ReadingEvent::getId, id)
                        .last("FOR UPDATE"));
    }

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
    default int edit(ReadingEvent event) {
        return update(
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getTitle, event.getTitle())
                        .set(ReadingEvent::getKind, event.getKind())
                        .set(ReadingEvent::getLocation, event.getLocation())
                        .set(ReadingEvent::getHost, event.getHost())
                        .set(ReadingEvent::getStartsAt, event.getStartsAt())
                        .set(ReadingEvent::getEndsAt, event.getEndsAt())
                        .set(ReadingEvent::getCapacity, event.getCapacity())
                        .set(ReadingEvent::getDescription, event.getDescription())
                        .set(ReadingEvent::getState, "DRAFT")
                        .in(ReadingEvent::getState, "DRAFT", "REJECTED")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, event.getId())
                        .eq(ReadingEvent::getRev, event.getRev()));
    }

    /** 旧版本不能送审。 */
    default int submit(long id, int rev) {
        return update(
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, "PENDING")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, id)
                        .eq(ReadingEvent::getRev, rev)
                        .in(ReadingEvent::getState, "DRAFT", "REJECTED"));
    }

    /** 结束场次后依然保留名单。 */
    default int finish(long id) {
        return update(
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, "FINISHED")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, id)
                        .eq(ReadingEvent::getState, "PUBLISHED"));
    }

    /** 取消前由服务层检查是否已有签到记录。 */
    default int cancel(long id) {
        return update(
                Wrappers.<ReadingEvent>lambdaUpdate()
                        .set(ReadingEvent::getState, "CANCELLED")
                        .setIncrBy(ReadingEvent::getRev, 1)
                        .eq(ReadingEvent::getId, id)
                        .in(ReadingEvent::getState, "PUBLISHED", "DRAFT", "REJECTED"));
    }
}
