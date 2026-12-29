package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.mapper.table.BookTableMapper;
import cn.shuxiang.room.mapper.table.CopyTableMapper;
import cn.shuxiang.room.mapper.table.FlowInstanceTableMapper;
import cn.shuxiang.room.mapper.table.LoanTableMapper;
import cn.shuxiang.room.mapper.table.MemberTableMapper;
import cn.shuxiang.room.mapper.table.ReadingEventTableMapper;
import cn.shuxiang.room.security.Actor;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** DashboardService 对应的数据访问入口。 */
@Repository
public class DashboardMapper {
    /** 统计借出、归还、到期和逾期的借阅单。 */
    private final LoanTableMapper loanTable;

    /** 统计书屋收录的书目数量。 */
    private final BookTableMapper bookTable;

    /** 统计馆藏总册数和在架册数。 */
    private final CopyTableMapper copyTable;

    /** 统计本月活动和即将举办或正在进行的活动。 */
    private final ReadingEventTableMapper readingEventTable;

    /** 统计有效读者和本月新增读者。 */
    private final MemberTableMapper memberTable;

    /** 统计当前用户可以审批的待办任务。 */
    private final FlowInstanceTableMapper flowInstanceTable;

    public DashboardMapper(
            LoanTableMapper loanTable,
            BookTableMapper bookTable,
            CopyTableMapper copyTable,
            ReadingEventTableMapper readingEventTable,
            MemberTableMapper memberTable,
            FlowInstanceTableMapper flowInstanceTable) {
        this.loanTable = loanTable;
        this.bookTable = bookTable;
        this.copyTable = copyTable;
        this.readingEventTable = readingEventTable;
        this.memberTable = memberTable;
        this.flowInstanceTable = flowInstanceTable;
    }

    /** 统计当前用户可办理的审批任务。 */
    public long pending(Actor actor) {
        return flowInstanceTable.selectCount(
                Wrappers.<FlowInstance>lambdaQuery()
                        .eq(FlowInstance::getState, "PENDING")
                        .eq(FlowInstance::getAssignedRole, actor.roleCode())
                        .and(
                                q ->
                                        q.ne(FlowInstance::getInitiatorId, actor.id())
                                                .or()
                                                .eq(FlowInstance::getAllowSelf, true)));
    }

    /** 应还日当天仍能按时归还。 */
    public long overdueCount(long memberId, LocalDate today) {
        return loanTable.overdueCount(memberId, today);
    }

    /** 统计逾期未还数量。 */
    public long overdue(LocalDate today) {
        return loanTable.selectCount(
                Wrappers.<Loan>lambdaQuery()
                        .isNull(Loan::getReturnedAt)
                        .lt(Loan::getDueDate, today));
    }

    /** 统计未注销的馆藏册数。 */
    public long copies() {
        return copyTable.selectCount(Wrappers.<Copy>lambdaQuery().ne(Copy::getState, "RETIRED"));
    }

    /** 统计书目数量。 */
    public long titles() {
        return bookTable.selectCount(null);
    }

    /** 统计在架册数。 */
    public long available() {
        return copyTable.selectCount(Wrappers.<Copy>lambdaQuery().eq(Copy::getState, "AVAILABLE"));
    }

    /** 统计未还借阅单。 */
    public long activeLoans() {
        return loanTable.selectCount(Wrappers.<Loan>lambdaQuery().isNull(Loan::getReturnedAt));
    }

    /** 统计今日借出数量。 */
    public long borrowedToday(LocalDate today) {
        return loanTable.selectCount(
                Wrappers.<Loan>lambdaQuery().ge(Loan::getBorrowedAt, today.atStartOfDay()));
    }

    /** 统计今日归还数量。 */
    public long returnedToday(LocalDate today) {
        return loanTable.selectCount(
                Wrappers.<Loan>lambdaQuery().ge(Loan::getReturnedAt, today.atStartOfDay()));
    }

    /** 统计今日应还数量。 */
    public long dueToday(LocalDate today) {
        return loanTable.selectCount(
                Wrappers.<Loan>lambdaQuery()
                        .isNull(Loan::getReturnedAt)
                        .eq(Loan::getDueDate, today));
    }

    /** 统计有效读者人数。 */
    public long activeMembers() {
        return memberTable.selectCount(Wrappers.<Member>lambdaQuery().eq(Member::getActive, true));
    }

    /** 统计本月新增读者。 */
    public long joined(LocalDate month) {
        return memberTable.selectCount(
                Wrappers.<Member>lambdaQuery()
                        .eq(Member::getActive, true)
                        .ge(Member::getJoinedOn, month));
    }

    /** 统计本月公开活动。 */
    public long monthlyEvents(LocalDate month) {
        return readingEventTable.selectCount(
                Wrappers.<ReadingEvent>lambdaQuery()
                        .in(ReadingEvent::getState, "PUBLISHED", "FINISHED")
                        .ge(ReadingEvent::getStartsAt, month.atStartOfDay())
                        .lt(ReadingEvent::getStartsAt, month.plusMonths(1).atStartOfDay()));
    }

    /** 统计未结束的已发布活动。 */
    public long upcoming(LocalDateTime now) {
        return readingEventTable.selectCount(
                Wrappers.<ReadingEvent>lambdaQuery()
                        .eq(ReadingEvent::getState, "PUBLISHED")
                        .gt(ReadingEvent::getEndsAt, now));
    }

    /** 工作台显示最近四场已发布且尚未结束的活动。 */
    public List<Row> agenda(LocalDateTime now) {
        return readingEventTable.agenda(now);
    }

    /** 按借出次数取指定日期以来最热门的五种书。 */
    public List<Row> popular(LocalDateTime start) {
        return bookTable.popular(start);
    }

    /** 取最早需要归还的五张未还借阅单。 */
    public List<Row> reminders(LocalDate today, LocalDate until) {
        return loanTable.reminders(today, until);
    }

    /** 按日期汇总借出或归还册数，统计区间包含开始时间，不包含结束时间。 */
    public List<Row> dailyTrend(boolean borrowed, LocalDateTime start, LocalDateTime end) {
        return loanTable.dailyTrend(borrowed, start, end);
    }
}
