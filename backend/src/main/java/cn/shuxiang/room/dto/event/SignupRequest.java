package cn.shuxiang.room.dto.event;

import jakarta.validation.constraints.*;

import java.util.*;

/** 馆员代报时传入读者主键。读者自助报名时由后端从会话确定本人身份。 */
public record SignupRequest(Long memberId) {}
