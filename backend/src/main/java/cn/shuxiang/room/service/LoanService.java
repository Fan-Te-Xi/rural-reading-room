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

/** 借阅资格校验与借还事务。由 LoanController 传入已校验的参数。 */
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

    /** 先检查读者资格，再锁实物并登记借阅。库存、借单和审计日志共同提交或回滚。 */
    @Transactional
    public Row borrow(Actor actor, CheckoutRequest input) {
        RoomSettings settings = repo.settings();
        Member member = repo.lockMember(input.cardNo().strip().toUpperCase(Locale.ROOT));
        Problem.check(member != null, "未找到该借阅证");
        Problem.check(member.active(), "借阅证已停用");
        checkOverdue(member.id(), settings);
        Problem.check(repo.activeCount(member.id()) < settings.loanLimit(), "已达到借阅上限，请先还书");

        // 始终先锁读者再锁实物。复本变化、建单和日志在同一个事务中完成。
        Copy copy = repo.lockCopy(input.barcode().strip().toUpperCase(Locale.ROOT));
        Problem.check(copy != null, "馆藏码不存在");
        if (!"AVAILABLE".equals(copy.state())) throw Problem.conflict("此册已借出、维修中或已注销");
        repo.lendCopy(copy.id());
        LocalDate dueDate = db.today().plusDays(settings.loanDays());
        long id = repo.insert(copy.id(), member.id(), dueDate, actor.id());
        db.audit(actor, "借出图书", copy.barcode() + " → " + member.cardNo());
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
        repo.extend(id, input.renewed(), loan.dueDate().plusDays(settings.loanDays()));
        db.audit(actor, "续借图书", "借阅单 #" + id);
        return repo.detail(id);
    }
}
