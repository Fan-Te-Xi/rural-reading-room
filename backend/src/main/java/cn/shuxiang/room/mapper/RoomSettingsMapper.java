package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.RoomSettings;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.Select;

/** 书屋设置。服务层使用 selectById(1) 读取借期、借阅上限和逾期限制。 */
public interface RoomSettingsMapper extends BaseMapper<RoomSettings> {

    /** 提供给登录页和设置页的完整配置。 */
    @Select("select * from room_settings where id=1")
    Row settings();
}
