package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.mapper.table.CopyTableMapper;
import cn.shuxiang.room.mapper.table.LoanTableMapper;
import cn.shuxiang.room.mapper.table.MemberTableMapper;
import cn.shuxiang.room.mapper.table.RoomSettingsTableMapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** LoanService 对应的数据访问入口。 */
@Repository
public class LoanMapper {
    /** 查询和保存借阅单，办理归还与续借。 */
    private final LoanTableMapper loanTable;

    /** 按借阅证号查找并锁定读者档案。 */
    private final MemberTableMapper memberTable;

    /** 按馆藏码查找具体的一册书并更新借还状态。 */
    private final CopyTableMapper copyTable;

    /** 读取借期、借阅上限、续借次数和逾期限制。 */
    private final RoomSettingsTableMapper roomSettingsTable;

    public LoanMapper(
            LoanTableMapper loanTable,
            MemberTableMapper memberTable,
            CopyTableMapper copyTable,
            RoomSettingsTableMapper roomSettingsTable) {
        this.loanTable = loanTable;
        this.memberTable = memberTable;
        this.copyTable = copyTable;
        this.roomSettingsTable = roomSettingsTable;
    }

    /** 逾期记录按应还日期排序，其余记录按借出时间从新到旧排列。 */
    public Page<Row> loans(
            Page<Row> page, String term, String state, Long memberId, LocalDate today) {
        return loanTable.loans(page, term, state, memberId, today);
    }

    /** 多读一行让服务层判断导出是否超过一万条。 */
    public List<Row> exportRows(String term, String state, Long memberId, LocalDate today) {
        return loanTable.exportRows(term, state, memberId, today);
    }

    /** 全馆共用一套借阅规则，固定读取编号为 1 的记录。 */
    public RoomSettings current() {
        return roomSettingsTable.current();
    }

    /** 先锁证再数借单，避免同一个人同时在两个窗口突破借阅上限。 */
    public Member lockMember(String cardNo) {
        return memberTable.lockMember(cardNo);
    }

    /** 只数未归还的借单。历史借过 20 册、还了 18 册，结果就是 2。 */
    public long activeCount(long memberId) {
        return loanTable.activeCount(memberId);
    }

    /** 借出前按条码锁定实物。同一册书的第二个请求必须等第一个事务结束。 */
    public Copy lockByBarcode(String barcode) {
        return copyTable.lockByBarcode(barcode);
    }

    /** 只有在架的书能改成在借，返回值是实际改动的行数。 */
    public int lendCopy(long id) {
        return copyTable.lendCopy(id);
    }

    /** 新增借阅单。 */
    public int insertLoan(Loan item) {
        return loanTable.insert(item);
    }

    /** 查询一张借阅单及其书名、馆藏码和读者信息。 */
    public Row detail(long id, LocalDate today) {
        return loanTable.detail(id, today);
    }

    /** 应还日当天仍能按时归还。 */
    public long overdueCount(long memberId, LocalDate today) {
        return loanTable.overdueCount(memberId, today);
    }

    /** 续借与归还都先锁同一张借单，避免两个窗口同时修改。 */
    public Loan lockLoan(long id) {
        return loanTable.lockLoan(id);
    }

    /** 保留 copy_id 追踪历史，只释放唯一占用键 open_copy_id，下一位读者才能借走这一册。 */
    public int close(long id, long actorId, LocalDateTime now) {
        return loanTable.close(id, actorId, now);
    }

    /** 成功归还后重新上架。 */
    public int releaseCopy(long id) {
        return copyTable.releaseCopy(id);
    }

    /** 按读者编号查找档案。 */
    public Member findMember(long id) {
        return memberTable.selectById(id);
    }

    /** 要求页面的续借次数与数据库相同，防止连续点击造成重复续借。 */
    public int extend(long id, int renewed, LocalDate dueDate) {
        return loanTable.extend(id, renewed, dueDate);
    }
}
