package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.flow.DecisionRequest;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 流程审批业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.FlowServiceImpl}。 */
public interface FlowService {
    /** 按使用者权限筛出可用于活动、表单或流程管理的模板。 */
    List<Row> templates(Actor actor);

    /** 列出可承担审核任务的角色，供流程设计器的角色下拉框使用。 */
    List<Row> roles();

    /** 校验节点和审核角色后保存模板，返回供活动或表单关联的编号。 */
    Map<String, Long> create(Actor actor, FlowTemplateRequest t);

    /** 更新模板版本，保留原业务用途。停用前检查是否仍有已发布表单依赖它。 */
    void edit(long id, Actor actor, FlowTemplateRequest t);

    /** 按待办、已办、本人发起或全部可见记录分页。查询条件由后端根据账号和角色决定。 */
    PageResult flows(Actor actor, String tab, int page, int size);

    /** 先核验访问范围，再返回申请快照及逐步处理记录，防止通过猜测编号读取他人材料。 */
    Row detail(long id, Actor actor);

    /** 接收审批动作，将当前账号、实例编号和预期节点交给引擎统一校验与提交。 */
    void decide(long id, Actor actor, DecisionRequest d);
}
