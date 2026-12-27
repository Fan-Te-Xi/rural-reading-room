package cn.shuxiang.room.entity;


/**
 * 书屋设置与借阅规则。对应 qinghe_library.room_settings 表的一行。
 *
 * @param id 单例编号，固定为 1，主键
 * @param roomName 书屋名称
 * @param loanDays 每次借阅天数
 * @param loanLimit 每人同时在借册数上限
 * @param renewLimit 每笔借阅可续借次数
 * @param blockOverdue 存在逾期时是否禁止新借
 * @param rev 并发修改版本号
 */
public record RoomSettings(
        Integer id,
        String roomName,
        Integer loanDays,
        Integer loanLimit,
        Integer renewLimit,
        Boolean blockOverdue,
        Integer rev) {}
