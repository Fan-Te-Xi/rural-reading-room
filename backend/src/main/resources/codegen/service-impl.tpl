package cn.shuxiang.room.generated.service.impl;

import cn.shuxiang.room.common.FormSchema;
import cn.shuxiang.room.generated.entity.@@class@@Entity;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import cn.shuxiang.room.common.GeneratedValues;
import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.common.Row;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.form.FormFieldDTO;
import cn.shuxiang.room.dto.generator.GeneratedRecordRequest;
import cn.shuxiang.room.exception.Problem;
import cn.shuxiang.room.generated.service.@@class@@Service;
import cn.shuxiang.room.mapper.generated.@@class@@Mapper;
import cn.shuxiang.room.security.Actor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 校验字段并保存记录，业务写入和操作日志共用事务。 */
@Service
public class @@class@@ServiceImpl implements @@class@@Service {
    /** 模块标题，用于标明操作日志中的业务名称。 */
    private static final String TITLE = @@title@@;

    /** 生成模块时保存的字段定义，采用 JSON 格式。 */
    private static final String SCHEMA = @@fields@@;

    /** 查询和保存当前模块的业务记录。 */
    private final @@class@@Mapper mapper;

    /** 解析字段配置、获取时间并记录操作日志。 */
    private final RoomSupport db;

    /** 经过校验的字段列表，用于检查用户提交的内容。 */
    private final List<FormFieldDTO> fields;

    public @@class@@ServiceImpl(RoomSupport db, @@class@@Mapper mapper) {
        this.mapper = mapper;
        this.db = db;
        this.fields = FormSchema.validate(db.decodeList(SCHEMA, FormFieldDTO.class));
    }

    @Override
    public PageResult list(int page, int size) {
        var result = mapper.selectPage(PageResult.<@@class@@Entity>typedRequest(page, size),
                Wrappers.<@@class@@Entity>query().orderByDesc("id"));
        var rows = new java.util.ArrayList<Row>();
        for (@@class@@Entity item : result.getRecords()) {
            Row row = new Row();
            row.put("id", item.getId());
            row.put("rev", item.getRev());
            row.put("creatorId", item.getCreatorId());
            row.put("createdAt", item.getCreatedAt());
            rows.add(row);
            var answers = new LinkedHashMap<String, String>();
@@read@@
            row.put("answers", answers);
        }
        return new PageResult(rows, result.getTotal(), page, size);
    }

    @Override
    @Transactional
    public Map<String, Long> add(GeneratedRecordRequest input, Actor actor) {
        var item = new @@class@@Entity();
        var values = GeneratedValues.bind(fields, input.answers());
        item.setCreatorId(actor.id());
        item.setCreatedAt(db.now());
@@assign@@
        Problem.changed(mapper.insert(item));
        db.audit(actor, "新增记录", TITLE + " #" + item.getId());
        return Map.of("id", item.getId());
    }

    @Override
    @Transactional
    public void update(long id, GeneratedRecordRequest input, Actor actor) {
        var values = GeneratedValues.bind(fields, input.answers());
        // 条件中包含版本号，避免覆盖他人刚提交的修改。
        var change = Wrappers.<@@class@@Entity>update().eq("id", id).eq("rev", input.rev());
@@update@@
        change.set("rev", input.rev() + 1);
        Problem.changed(mapper.update(change));
        db.audit(actor, "修改记录", TITLE + " #" + id);
    }

    @Override
    @Transactional
    public void delete(long id, int rev, Actor actor) {
        Problem.changed(mapper.delete(Wrappers.<@@class@@Entity>query().eq("id", id).eq("rev", rev)));
        db.audit(actor, "删除记录", TITLE + " #" + id);
    }
}
