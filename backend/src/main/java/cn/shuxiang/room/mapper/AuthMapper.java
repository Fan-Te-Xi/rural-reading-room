package cn.shuxiang.room.mapper;

import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.AppUser;
import cn.shuxiang.room.entity.Member;
import cn.shuxiang.room.mapper.table.AppRoleTableMapper;
import cn.shuxiang.room.mapper.table.AppUserTableMapper;
import cn.shuxiang.room.mapper.table.InstallInfoTableMapper;
import cn.shuxiang.room.mapper.table.MemberTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import org.springframework.stereotype.Repository;

import java.time.*;

/** AuthService 对应的数据访问入口。 */
@Repository
public class AuthMapper {
    /** 根据角色代码查询角色名称和最新权限。 */
    private final AppRoleTableMapper appRoleTable;

    /** 检查登录用户绑定的借阅证是否有效。 */
    private final MemberTableMapper memberTable;

    /** 检查数据库是否已完成初始化。 */
    private final InstallInfoTableMapper installInfoTable;

    /** 查询用户账号、核对登录版本并更新密码摘要。 */
    private final AppUserTableMapper appUserTable;

    public AuthMapper(
            AppRoleTableMapper appRoleTable,
            MemberTableMapper memberTable,
            InstallInfoTableMapper installInfoTable,
            AppUserTableMapper appUserTable) {
        this.appRoleTable = appRoleTable;
        this.memberTable = memberTable;
        this.installInfoTable = installInfoTable;
        this.appUserTable = appUserTable;
    }

    /** 检查数据库中是否存在编号为 1 的安装记录。 */
    public boolean installed() {
        return installInfoTable.installed();
    }

    /** 按用户名查找启用的账号和密码摘要。 */
    public AppUser loginUser(String username) {
        return appUserTable.selectOne(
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
        return appUserTable.selectOne(
                Wrappers.<AppUser>lambdaQuery()
                        .eq(AppUser::getId, id)
                        .eq(AppUser::getAuthVersion, version)
                        .eq(AppUser::getActive, true));
    }

    /** 检查借阅证是否有效。 */
    public boolean activeMember(Long memberId) {
        return memberTable.exists(
                Wrappers.<Member>lambdaQuery()
                        .eq(Member::getId, memberId)
                        .eq(Member::getActive, true));
    }

    /** 按角色代码查找角色。 */
    public AppRole findAppRole(String code) {
        return appRoleTable.selectById(code);
    }

    /** 修改密码前锁定账号。 */
    public AppUser lockPassword(long accountId) {
        return appUserTable.selectOne(
                Wrappers.<AppUser>lambdaQuery()
                        .select(AppUser::getPasswordHash, AppUser::getAuthVersion)
                        .eq(AppUser::getId, accountId)
                        .last("FOR UPDATE"));
    }

    /** 更新密码摘要并递增登录版本。 */
    public int updatePassword(String hash, long accountId, int version) {
        return appUserTable.update(
                Wrappers.<AppUser>lambdaUpdate()
                        .set(AppUser::getPasswordHash, hash)
                        .setIncrBy(AppUser::getAuthVersion, 1)
                        .eq(AppUser::getId, accountId)
                        .eq(AppUser::getAuthVersion, version));
    }
}
