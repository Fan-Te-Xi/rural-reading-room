package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.entity.InstallInfo;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

/** 读取书屋数据库的安装记录。 */
public interface InstallInfoTableMapper extends BaseMapper<InstallInfo> {
    /** 检查数据库中是否存在编号为 1 的安装记录。 */
    default boolean installed() {
        return exists(Wrappers.<InstallInfo>lambdaQuery().eq(InstallInfo::getId, 1));
    }
}
