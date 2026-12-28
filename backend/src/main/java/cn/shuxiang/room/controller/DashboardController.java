package cn.shuxiang.room.controller;

import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.DashboardService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 工作台和菜单提醒。例如有三册《边城》，其中一册借出，统计结果是 1 种书、3 册馆藏、1 笔在借。日期按书屋时区计算。 */
@RestController
@RequestMapping("/api")
public class DashboardController {
    /** 查询工作台统计数据、待办数量和逾期提醒。 */
    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    /** 统计当前用户可办理的待审批事项和可见的逾期记录。读者只看到本人的逾期数。 */
    @GetMapping("/inbox")
    public Result<Map<String, Long>> inbox(@AuthenticationPrincipal Actor actor) {
        return Result.success(service.inbox(actor));
    }

    /** 汇总馆藏、借阅、读者、活动与热门书目。days 只接受 7、14、30，借阅提醒另行检查权限。 */
    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('board')")
    public Result<Map<String, Object>> dashboard(
            @AuthenticationPrincipal Actor actor, @RequestParam(defaultValue = "7") int days) {
        return Result.success(service.dashboard(actor, days));
    }
}
