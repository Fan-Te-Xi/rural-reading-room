package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.ReadingEvent;
import cn.shuxiang.room.entity.Signup;
import cn.shuxiang.room.mapper.table.MemberTableMapper;
import cn.shuxiang.room.mapper.table.ReadingEventTableMapper;
import cn.shuxiang.room.mapper.table.SignupTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** EventService 对应的数据访问入口。 */
@Repository
public class EventMapper {
    /** 查询活动资料并更新活动状态。 */
    private final ReadingEventTableMapper readingEventTable;

    /** 管理活动报名、取消报名和签到记录。 */
    private final SignupTableMapper signupTable;

    /** 报名前核对读者的借阅证状态。 */
    private final MemberTableMapper memberTable;

    public EventMapper(
            ReadingEventTableMapper readingEventTable,
            SignupTableMapper signupTable,
            MemberTableMapper memberTable) {
        this.readingEventTable = readingEventTable;
        this.signupTable = signupTable;
        this.memberTable = memberTable;
    }

    /** 按用户权限、报名情况和时间筛选活动，未发布的草稿只对编辑人员可见。 */
    public Page<Row> events(
            Page<Row> page,
            String term,
            String state,
            boolean canEdit,
            Long readerId,
            LocalDateTime now) {
        return readingEventTable.events(page, term, state, canEdit, readerId, now);
    }

    /** 读者端只查自己的报名。 */
    public List<Signup> forReader(long memberId) {
        return signupTable.forReader(memberId);
    }

    /** 新增阅读活动。 */
    public int insertReadingEvent(ReadingEvent item) {
        return readingEventTable.insert(item);
    }

    /** 阅读活动详情包含报名人数和已签到人数。 */
    public Row detail(long id) {
        return readingEventTable.detail(id);
    }

    /** 修改被驳回的申请后，回到草稿等待重新提交。 */
    public int edit(ReadingEvent event) {
        return readingEventTable.edit(event);
    }

    /** 先锁活动，再检查剩余名额。 */
    public ReadingEvent lock(long id) {
        return readingEventTable.lock(id);
    }

    /** 旧版本不能送审。 */
    public int submit(long id, int rev) {
        return readingEventTable.submit(id, rev);
    }

    /** 判断是否已有到场读者。 */
    public long attendedCount(long id) {
        return signupTable.attendedCount(id);
    }

    /** 取消前由服务层检查是否已有签到记录。 */
    public int cancel(long id) {
        return readingEventTable.cancel(id);
    }

    /** 结束场次后依然保留名单。 */
    public int finish(long id) {
        return readingEventTable.finish(id);
    }

    /** 按报名先后顺序查询指定活动的读者名单。 */
    public List<Row> signups(long id) {
        return signupTable.signups(id);
    }

    /** 报名时锁定借阅证，避免同时停用。 */
    public Boolean lockActive(long id) {
        return memberTable.lockActive(id);
    }

    /** 检查读者是否已报名。 */
    public boolean alreadyRegistered(long id, long member) {
        return signupTable.exists(
                Wrappers.<Signup>lambdaQuery()
                        .eq(Signup::getEventId, id)
                        .eq(Signup::getMemberId, member));
    }

    /** 统计活动报名人数。 */
    public long signupCount(long id) {
        return signupTable.selectCount(Wrappers.<Signup>lambdaQuery().eq(Signup::getEventId, id));
    }

    /** 新增报名记录。 */
    public int insertSignup(Signup item) {
        return signupTable.insert(item);
    }

    /** 只撤销未签到的报名。 */
    public int cancelSignup(long id, long memberId) {
        return signupTable.cancelSignup(id, memberId);
    }

    /** 重复点击时不能覆盖首次签到时间。 */
    public int checkIn(long id, long memberId, LocalDateTime now) {
        return signupTable.checkIn(id, memberId, now);
    }
}
