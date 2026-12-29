package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.InstallInfo;
import cn.shuxiang.room.entity.Member;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Repository;

import java.time.*;

/** AuthService 对应的数据访问入口。 */
@Repository
public class AuthMapper {
    /** 执行本模块的查询和写入。 */
    private final PlusSql sql;

    public AuthMapper(PlusSql sql) {
        this.sql = sql;
    }

    /** 检查数据库中是否存在编号为 1 的安装记录。 */
    public boolean installed() {
        return sql.exists(
                InstallInfo.class, Wrappers.<InstallInfo>lambdaQuery().eq(InstallInfo::getId, 1));
    }

    /** 按用户名查找启用的账号和密码摘要。 */
    public AppUser loginUser(String username) {
        return sql.selectOne(
                AppUser.class,
                Wrappers.<AppUser>lambdaQuery()
                        .select(
                                AppUser::getId,
                                AppUser::getUsername,
                                AppUser::getDisplayName,
                                AppUser::getRoleCode,
                                AppUser::getMemberId,
                                AppUser::getAuthVersion,
                                AppUser::getPasswordHash)
                        .eq(AppUser::getUsername, username)
                        .eq(AppUser::getActive, true));
    }

    /** 按账号编号和登录版本核对身份。 */
    public AppUser sessionUser(long id, long version) {
        return sql.selectOne(
                AppUser.class,
                Wrappers.<AppUser>lambdaQuery()
                        .eq(AppUser::getId, id)
                        .eq(AppUser::getAuthVersion, version)
                        .eq(AppUser::getActive, true));
    }

    /** 检查借阅证是否有效。 */
    public boolean activeMember(Long memberId) {
        return sql.exists(
                Member.class,
                Wrappers.<Member>lambdaQuery()
                        .eq(Member::getId, memberId)
                        .eq(Member::getActive, true));
    }

    /** 按角色代码查找角色。 */
    public AppRole findAppRole(String code) {
        return sql.selectById(AppRole.class, code);
    }

    /** 修改密码前锁定账号。 */
    public AppUser lockPassword(long accountId) {
        return sql.selectOne(
                AppUser.class,
                Wrappers.<AppUser>lambdaQuery()
                        .select(AppUser::getPasswordHash, AppUser::getAuthVersion)
                        .eq(AppUser::getId, accountId)
                        .last("FOR UPDATE"));
    }

    /** 更新密码摘要并递增登录版本。 */
    public int updatePassword(String hash, long accountId, int version) {
        return sql.update(
                AppUser.class,
                Wrappers.<AppUser>lambdaUpdate()
                        .set(AppUser::getPasswordHash, hash)
                        .setIncrBy(AppUser::getAuthVersion, 1)
                        .eq(AppUser::getId, accountId)
                        .eq(AppUser::getAuthVersion, version));
    }

    /** 读取账号的基本信息，不查询密码。 */
    public AppUser findUser(long id) {
        return sql.selectById(AppUser.class, id);
    }
}
