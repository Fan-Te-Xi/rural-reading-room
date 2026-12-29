package cn.shuxiang.room.mapper;

import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.flow.FlowTemplateRequest;
import cn.shuxiang.room.entity.AppRole;
import cn.shuxiang.room.entity.FlowInstance;
import cn.shuxiang.room.entity.FlowTemplate;
import cn.shuxiang.room.entity.FormDef;
import cn.shuxiang.room.mapper.table.AppRoleTableMapper;
import cn.shuxiang.room.mapper.table.FlowHistoryTableMapper;
import cn.shuxiang.room.mapper.table.FlowInstanceTableMapper;
import cn.shuxiang.room.mapper.table.FlowTemplateTableMapper;
import cn.shuxiang.room.mapper.table.FormDefTableMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.springframework.stereotype.Repository;

import java.time.*;
import java.util.List;

/** FlowService 对应的数据访问入口。 */
@Repository
public class FlowMapper {
    /** 查询拥有审批权限的角色。 */
    private final AppRoleTableMapper appRoleTable;

    /** 检查已发布的表单是否正在使用待停用的审批模板。 */
    private final FormDefTableMapper formDefTable;

    /** 读取提交审批时保存的业务内容。 */
    private final FlowInstanceTableMapper flowInstanceTable;

    /** 检查当前用户是否办理过这份申请。 */
    private final FlowHistoryTableMapper flowHistoryTable;

    /** 管理审批模板并查询申请列表、详情和办理记录。 */
    private final FlowTemplateTableMapper flowTemplateTable;

    public FlowMapper(
            AppRoleTableMapper appRoleTable,
            FormDefTableMapper formDefTable,
            FlowInstanceTableMapper flowInstanceTable,
            FlowHistoryTableMapper flowHistoryTable,
            FlowTemplateTableMapper flowTemplateTable) {
        this.appRoleTable = appRoleTable;
        this.formDefTable = formDefTable;
        this.flowInstanceTable = flowInstanceTable;
        this.flowHistoryTable = flowHistoryTable;
        this.flowTemplateTable = flowTemplateTable;
    }

    /** 按权限查询流程模板。 */
    public List<FlowTemplate> templates(boolean all) {
        return flowTemplateTable.selectList(
                Wrappers.<FlowTemplate>lambdaQuery()
                        .eq(!all, FlowTemplate::getEnabled, true)
                        .orderByAsc(FlowTemplate::getId));
    }

    /** 按角色代码查询角色。 */
    public List<AppRole> reviewRoles() {
        return appRoleTable.selectList(
                Wrappers.<AppRole>lambdaQuery().orderByAsc(AppRole::getCode));
    }

    /** 新增流程模板。 */
    public int insertFlowTemplate(FlowTemplate item) {
        return flowTemplateTable.insert(item);
    }

    /** 加锁后再检查模板，以免编辑与送审同时发生。 */
    public FlowTemplate lockTemplate(long id) {
        return flowTemplateTable.lockTemplate(id);
    }

    /** 检查是否有发布中的表单依赖此模板。 */
    public boolean publishedForms(long id) {
        return formDefTable.exists(
                Wrappers.<FormDef>lambdaQuery()
                        .eq(FormDef::getFlowId, id)
                        .eq(FormDef::getPublished, true));
    }

    /** 修改模板并检查版本。 */
    public int updateTemplate(FlowTemplateRequest t, String nodes, long id) {
        return flowTemplateTable.update(
                Wrappers.<FlowTemplate>lambdaUpdate()
                        .set(FlowTemplate::getName, t.name().strip())
                        .set(FlowTemplate::getNodes, nodes)
                        .set(FlowTemplate::getEnabled, t.enabled())
                        .setIncrBy(FlowTemplate::getRev, 1)
                        .eq(FlowTemplate::getId, id)
                        .eq(FlowTemplate::getRev, t.rev())
                        .eq(FlowTemplate::getPurpose, t.purpose()));
    }

    /** 按发起人、办理历史或分派角色筛选申请，普通用户只能看与自己有关的任务。 */
    public Page<Row> flows(Page<Row> page, String tab, long actorId, String role, boolean admin) {
        return flowInstanceTable.flows(page, tab, actorId, role, admin);
    }

    /** 先查摘要，服务层确认访问权限后才读取申请内容。 */
    public Row summary(long id) {
        return flowInstanceTable.summary(id);
    }

    /** 检查用户是否办理过指定申请，决定他能否查看详情。 */
    public boolean participated(long instanceId, long actorId) {
        return flowHistoryTable.participated(instanceId, actorId);
    }

    /** 查询提交时的业务内容。 */
    public FlowInstance payload(long id) {
        return flowInstanceTable.selectOne(
                Wrappers.<FlowInstance>lambdaQuery()
                        .select(FlowInstance::getPayload)
                        .eq(FlowInstance::getId, id));
    }

    /** 按操作先后顺序查询审批历史。 */
    public List<Row> listByInstance(long id) {
        return flowHistoryTable.listByInstance(id);
    }
}
