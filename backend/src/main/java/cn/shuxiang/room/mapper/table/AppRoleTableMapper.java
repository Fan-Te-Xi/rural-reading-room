package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.entity.AppRole;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import java.util.List;

/** 按角色代码读取和维护权限。 */
public interface AppRoleTableMapper extends BaseMapper<AppRole> {
    /** 先显示系统内置角色，再按角色代码排序。 */
    default List<AppRole> listForAdmin() {
        return selectList(
                Wrappers.<AppRole>lambdaQuery()
                        .orderByDesc(AppRole::getBuiltIn)
                        .orderByAsc(AppRole::getCode));
    }

    /** 编辑角色或账号前锁定管理员角色，避免并发修改导致审批无人办理。 */
    default AppRole lockAdmin() {
        return selectOne(
                Wrappers.<AppRole>lambdaQuery().eq(AppRole::getCode, "ADMIN").last("FOR UPDATE"));
    }
}
