package cn.shuxiang.room.mapper;

import cn.shuxiang.room.entity.AppUser;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

/** 账号查询、创建和修改由 MyBatis-Plus 根据 AppUser 生成 SQL。 */
public interface AuthMapper extends BaseMapper<AppUser> {

    /** 统计有资格审批的账号，禁止自审时排除申请人。 */
    default long reviewers(String role, boolean allowSelf, long actorId) {
        return selectCount(
                Wrappers.<AppUser>lambdaQuery()
                        .eq(AppUser::getActive, true)
                        .eq(AppUser::getRoleCode, role)
                        .ne(!allowSelf, AppUser::getId, actorId));
    }
}
