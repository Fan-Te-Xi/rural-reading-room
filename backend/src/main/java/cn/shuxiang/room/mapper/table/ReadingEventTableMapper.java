package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.ReadingEvent;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 管理阅读活动及其报名统计。 */
public interface ReadingEventTableMapper extends BaseMapper<ReadingEvent> {
    /** 先锁活动，再检查剩余名额。 */
    default ReadingEvent lock(long id) {
        return selectOne(
                Wrappers.<ReadingEvent>lambdaQuery()
                        .eq(ReadingEvent::getId, id)
                        .last("FOR UPDATE"));
    }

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

    /** 阅读活动详情包含报名人数和已签到人数。 */
    default Row detail(long id) {
        return withAttendance(null, Wrappers.<ReadingEvent>query().eq("e.id", id)).stream()
                .findFirst()
                .orElse(null);
    }

    /** 按用户权限、报名情况和时间筛选活动，未发布的草稿只对编辑人员可见。 */
    default Page<Row> events(
            Page<Row> page,
            String term,
            String state,
            boolean canEdit,
            Long readerId,
            LocalDateTime now) {
        var query =
                Wrappers.<ReadingEvent>query()
                        .apply(
                                "(lower(e.title) like {0} escape '!' or lower(e.location) like {0}"
                                        + " escape '!' or lower(e.kind) like {0} escape '!')",
                                term)
                        .in(!canEdit, "e.state", "PUBLISHED", "FINISHED", "CANCELLED")
                        .exists(
                                readerId != null,
                                "select 1 from signup s where s.event_id=e.id and s.member_id={0}",
                                readerId);
        if ("upcoming".equals(state))
            query.eq("e.state", "PUBLISHED").gt("e.ends_at", now).orderByAsc("e.starts_at", "e.id");
        else query.eq(!"all".equals(state), "e.state", state).orderByDesc("e.id");
        page.setRecords(withAttendance(page, query));
        return page;
    }

    /** 工作台显示最近四场已发布且尚未结束的活动。 */
    default List<Row> agenda(LocalDateTime now) {
        return withAttendance(
                null,
                Wrappers.<ReadingEvent>query()
                        .eq("e.state", "PUBLISHED")
                        .gt("e.ends_at", now)
                        .orderByAsc("e.starts_at", "e.id")
                        .last("LIMIT 4"));
    }

    /** 将活动与报名、签到人数一起返回。 */
    List<Row> withAttendance(
            Page<Row> page, @Param(Constants.WRAPPER) QueryWrapper<ReadingEvent> query);
}
