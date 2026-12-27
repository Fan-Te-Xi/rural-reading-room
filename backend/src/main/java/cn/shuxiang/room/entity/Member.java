package cn.shuxiang.room.entity;

import java.time.LocalDate;

/**
 * 读者与借阅证。对应 qinghe_library.member 表的一行。
 *
 * @param id 读者编号，主键
 * @param cardNo 借阅证号，唯一
 * @param name 读者姓名
 * @param phone 联系电话
 * @param village 村组或住址
 * @param active 借阅证是否有效
 * @param joinedOn 办证日期
 * @param rev 并发修改版本号
 */
public record Member(
        Long id,
        String cardNo,
        String name,
        String phone,
        String village,
        Boolean active,
        LocalDate joinedOn,
        Integer rev) {}
