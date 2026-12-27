package cn.shuxiang.room.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 借阅与归还记录。对应 qinghe_library.loan 表的一行。
 *
 * @param id 借阅单编号，主键
 * @param copyId 馆藏复本编号，关联 copy
 * @param memberId 借书人编号，关联 member
 * @param borrowedAt 借出时间
 * @param dueDate 当前应还日期
 * @param renewed 已续借次数
 * @param returnedAt 归还时间，未归还时为空
 * @param issuedBy 借出经办账号编号，关联 app_user
 * @param receivedBy 归还经办账号编号，关联 app_user
 * @param openCopyId 在借复本唯一键，归还后置空，关联 copy
 */
public record Loan(
        Long id,
        Long copyId,
        Long memberId,
        LocalDateTime borrowedAt,
        LocalDate dueDate,
        Integer renewed,
        LocalDateTime returnedAt,
        Long issuedBy,
        Long receivedBy,
        Long openCopyId) {}
