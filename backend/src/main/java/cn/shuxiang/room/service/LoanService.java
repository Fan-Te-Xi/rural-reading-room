package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Csv;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.loan.CheckoutRequest;
import cn.shuxiang.room.dto.loan.RenewRequest;
import cn.shuxiang.room.entity.Copy;
import cn.shuxiang.room.entity.Loan;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.entity.RoomSettings;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.repository.LoanRepository;
import cn.shuxiang.room.repository.Store;
import cn.shuxiang.room.security.Actor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** 借阅业务。{@code @Service} 让 Spring 管理这个类。控制器负责接收请求，这里判断能不能借，具体的读写语句放在 LoanRepository。 */
@Service
public class LoanService {
    private final Store db;
    private final LoanRepository repo;

    public LoanService(LoanRepository repo, Store db) {
        this.db = db;
        this.repo = repo;
    }

    /** 馆员检索借阅台账，读者自助查询则由 self 强制限定本人。 */
    public Store.Page loans(String q, String state, Long memberId, int page, int size) {
        return repo.loans(q, state, memberId, page, size);
    }

    /** 沿用列表的筛选条件导出 CSV，另行检查导出权限并记录操作。 */
    public org.springframework.http.ResponseEntity<byte[]> export(
            Actor actor, String q, String state, Long memberId) {

        var result = repo.exportRows(q, state, memberId);
        Problem.check(result.size() <= 10000, "单次最多导出一万条，请缩小查询范围");
        var file = new Csv("书名", "馆藏码", "读者", "借阅证号", "借出时间", "应还日期", "实际归还", "续借次数", "状态");
        for (var r : result)
            file.add(
                    r.str("title"),
                    r.str("barcode"),
                    r.str("name"),
                    r.str("cardNo"),
                    r.time("borrowedAt"),
                    r.date("dueDate"),
                    r.time("returnedAt"),
                    r.num("renewed"),
                    switch (r.str("state")) {
                        case "OVERDUE" -> "逾期";
                        case "RETURNED" -> "已还";
                        default -> "在借";
                    });
        db.audit(actor, "导出借阅", result.size() + " 条");
        return file.send("loans-" + db.today());
    }

    /** 读者端从登录身份取得 memberId，不能通过请求参数指定其他读者。 */
    public Store.Page self(Actor actor, String state, int page, int size) {
        return repo.loans("", state, actor.readerId(), page, size);
    }

    /**
     * 办理一次借出。借阅证上的人是借书人，登录系统的馆员是经办人，两者要分别保存。
     *
     * <p>{@code @Transactional} 把库存、借单和操作日志放在同一个事务里。假如已把书改成在借，随后建单失败并抛出运行时异常，Spring 会撤销本次库存修改。
     *
     * @param actor 当前经办人，编号写入 loan.issued_by
     * @param input 前端提交的证号和馆藏码
     * @return 联查后的借单，包含页面要显示的书名、证号和应还日
     * @throws Problem 证件不可用、借阅超限或实物不可借时给出具体原因
     */
    @Transactional
    public Row borrow(Actor actor, CheckoutRequest input) {
        // 以提交当时的借阅规则为准。打开弹窗后，管理员可能刚好调整了借期。
        RoomSettings settings = repo.settings();
        // 例如还剩一个借阅名额，两个窗口同时替这个人借不同的书，先锁读者行才能依次检查剩余名额。
        Member member = repo.lockMember(input.cardNo().strip().toUpperCase(Locale.ROOT));
        Problem.check(member != null, "未找到该借阅证");
        Problem.check(member.active(), "借阅证已停用");
        checkOverdue(member.id(), settings);
        Problem.check(repo.activeCount(member.id()) < settings.loanLimit(), "已达到借阅上限，请先还书");

        // 再锁手里这一册。即使两位读者都看见“在架”，后提交的人也必须等前一笔完成后再读状态。
        Copy copy = repo.lockCopy(input.barcode().strip().toUpperCase(Locale.ROOT));
        Problem.check(copy != null, "馆藏码不存在");
        if (!"AVAILABLE".equals(copy.state())) throw Problem.conflict("此册已借出、维修中或已注销");
        // 改的是复本 copy 的状态，同一个书名下的其他册仍可正常外借。
        repo.lendCopy(copy.id());
        LocalDate dueDate = db.today().plusDays(settings.loanDays());
        // 例如读者编号 2 借走复本 631，数据库另外生成借单 773。以后续借、归还用的是 773。
        long id = repo.insert(copy.id(), member.id(), dueDate, actor.id());
        db.audit(actor, "借出图书", copy.barcode() + " → " + member.cardNo());
        // loan 只存编号。再联查一次，弹窗才拿得到《边城》这样的书名和应还日。
        return repo.detail(id);
    }

    /** 应还日当天仍可借还。只有未归还且早于今天的记录才算逾期。 */
    private void checkOverdue(long memberId, RoomSettings settings) {
        if (settings.blockOverdue()) Problem.check(!repo.hasOverdue(memberId), "该读者还有逾期未还图书，请先归还");
    }

    /** 关闭借单后释放实物。任一步失败时回滚本次归还。 */
    @Transactional
    public Row giveBack(long id, Actor actor) {
        Loan loan = repo.lockLoan(id);
        if (loan.returnedAt() != null) throw Problem.conflict("这本书已归还，无需重复办理");
        // 先给借单补上归还时间，再让实物恢复可借。保留借单，下次还能查到谁借过它。
        repo.close(id, actor.id());
        repo.releaseCopy(loan.copyId());
        db.audit(actor, "归还图书", "借阅单 #" + id);
        return repo.detail(id);
    }

    /** 读者只能续借本人的书，馆员可代办。借期从原应还日开始延长。 */
    @Transactional
    public Row renew(long id, Actor actor, RenewRequest input) {
        Loan loan = repo.lockLoan(id);
        Problem.allow(actor.can("loan.edit") || Objects.equals(actor.memberId(), loan.memberId()));
        RoomSettings settings = repo.settings();
        Problem.check(repo.activeMember(loan.memberId()), "借阅证已停用");
        Problem.check(
                loan.returnedAt() == null && !loan.dueDate().isBefore(db.today()), "已还或逾期的书不能续借");
        checkOverdue(loan.memberId(), settings);
        Problem.check(loan.renewed() < settings.renewLimit(), "已达续借次数上限");
        // 从原应还日往后加。例如 1 月 26 日到期、续借 30 天，新的应还日为 2 月 25 日。
        repo.extend(id, input.renewed(), loan.dueDate().plusDays(settings.loanDays()));
        db.audit(actor, "续借图书", "借阅单 #" + id);
        return repo.detail(id);
    }
}
