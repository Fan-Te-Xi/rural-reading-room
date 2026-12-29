package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.entity.RoomSettings;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

/** 读取或修改编号为 1 的书屋设置。 */
public interface RoomSettingsTableMapper extends BaseMapper<RoomSettings> {
    /** 全馆共用一套借阅规则，固定读取编号为 1 的记录。 */
    default RoomSettings current() {
        return selectById(1);
    }

    /** 只有页面版本与数据库一致时才保存新规则。 */
    default int saveRules(RoomSettings settings) {
        return update(
                Wrappers.<RoomSettings>lambdaUpdate()
                        .set(RoomSettings::getRoomName, settings.getRoomName())
                        .set(RoomSettings::getLoanDays, settings.getLoanDays())
                        .set(RoomSettings::getLoanLimit, settings.getLoanLimit())
                        .set(RoomSettings::getRenewLimit, settings.getRenewLimit())
                        .set(RoomSettings::getBlockOverdue, settings.getBlockOverdue())
                        .setIncrBy(RoomSettings::getRev, 1)
                        .eq(RoomSettings::getId, 1)
                        .eq(RoomSettings::getRev, settings.getRev()));
    }
}
