package cn.shuxiang.room.dto.event;

/**
 * 馆员代报名时指定读者，读者自行报名时使用登录身份。
 *
 * @param memberId 代报名时选择的读者编号，读者自己报名时从登录身份获取
 */
public record SignupRequest(
        // 报名读者的编号。
        Long memberId) {}
