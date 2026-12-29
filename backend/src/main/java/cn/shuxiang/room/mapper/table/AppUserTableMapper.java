package cn.shuxiang.room.mapper.table;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.entity.AppUser;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.apache.ibatis.annotations.Param;

/** 账号查询、创建和修改由 MyBatis-Plus 根据 AppUser 生成 SQL。 */
public interface AppUserTableMapper extends BaseMapper<AppUser> {
    /** 统计有资格审批的账号，禁止自审时排除申请人。 */
    default long reviewers(String role, boolean allowSelf, long actorId) {
        return selectCount(
                Wrappers.<AppUser>lambdaQuery()
                        .eq(AppUser::getActive, true)
                        .eq(AppUser::getRoleCode, role)
                        .ne(!allowSelf, AppUser::getId, actorId));
    }

    /** 用登录名或显示名称分页查找账号，查询结果不含密码摘要。 */
    default Page<Row> searchUsers(Page<Row> page, String term) {
        var query =
                Wrappers.<AppUser>query()
                        .apply(
                                "lower(u.username) like {0} escape '!' or lower(u.display_name)"
                                        + " like {0} escape '!'",
                                term)
                        .orderByAsc("u.id");
        return userPage(page, query);
    }

    /** 查询账号及其关联的角色名称和借阅证信息。 */
    Page<Row> userPage(Page<Row> page, @Param(Constants.WRAPPER) QueryWrapper<AppUser> query);
}
