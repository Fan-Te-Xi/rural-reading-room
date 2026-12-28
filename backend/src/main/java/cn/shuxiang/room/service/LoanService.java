package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.loan.CheckoutRequest;
import cn.shuxiang.room.dto.loan.RenewRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 图书借阅业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.LoanServiceImpl}。 */
public interface LoanService {
    /** 馆员检索借阅台账，读者自助查询则由 self 强制限定本人。 */
    PageResult loans(String q, String state, Long memberId, int page, int size);

    /** 沿用列表的筛选条件导出 CSV，另行检查导出权限并记录操作。 */
    org.springframework.http.ResponseEntity<byte[]> export(
            Actor actor, String q, String state, Long memberId);

    /** 读者端从登录身份取得 memberId，不能通过请求参数指定其他读者。 */
    PageResult self(Actor actor, String state, int page, int size);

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
    Row borrow(Actor actor, CheckoutRequest input);

    /** 关闭借单后释放实物。任一步失败时回滚本次归还。 */
    Row giveBack(long id, Actor actor);

    /** 读者只能续借本人的书，馆员可代办。借期从原应还日开始延长。 */
    Row renew(long id, Actor actor, RenewRequest input);
}
