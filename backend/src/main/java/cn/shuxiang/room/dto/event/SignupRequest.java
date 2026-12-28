package cn.shuxiang.room.dto.event;

/**
 * 馆员代报时传入读者主键。读者自助报名时由后端从会话确定本人身份。
 *
 * @param memberId 代报名时选择的读者编号，读者自己报名时从登录身份获取
 */
public record SignupRequest(Long memberId) {}
