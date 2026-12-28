package cn.shuxiang.room.service;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.form.FormDefinitionRequest;
import cn.shuxiang.room.dto.form.FormEntryRequest;
import cn.shuxiang.room.security.Actor;

import java.util.*;

/** 在线表单业务接口。控制器依赖此接口，具体步骤和事务见 {@link cn.shuxiang.room.service.impl.FormServiceImpl}。 */
public interface FormService {
    /** 按权限获取表单及关联流程。普通填报人只能选择已经发布的表单。 */
    List<Row> list(Actor actor);

    /** 新增表单定义，返回表单主键。只有提交答案时才会生成填报记录。 */
    Map<String, Long> create(Actor actor, FormDefinitionRequest d);

    /** 按 rev 更新定义及发布状态，旧填报仍按照各自的字段快照展示。 */
    void update(long id, Actor actor, FormDefinitionRequest d);

    /** 核对版本后保存答案快照。绑定流程时同步创建审批实例，任一环节失败都不保留半份记录。 */
    Map<String, Object> fill(long id, Actor actor, FormEntryRequest input);

    /** 分页读取历史填报。表单设计人员可查全部记录，普通用户只可查本人提交的数据。 */
    PageResult entries(Actor actor, Long formId, int page, int size);
}
