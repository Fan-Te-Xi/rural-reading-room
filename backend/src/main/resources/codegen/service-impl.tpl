package cn.shuxiang.room.generated.service.impl;

import cn.shuxiang.room.common.FormSchema;
import cn.shuxiang.room.common.GeneratedId;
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
    private static final String TITLE = @@title@@;
    private static final String SCHEMA = @@fields@@;

    private final @@class@@Mapper mapper;
    private final RoomSupport db;
    private final List<FormFieldDTO> fields;

    public @@class@@ServiceImpl(RoomSupport db, @@class@@Mapper mapper) {
        this.mapper = mapper;
        this.db = db;
        this.fields = FormSchema.validate(db.decodeList(SCHEMA, FormFieldDTO.class));
    }

    @Override
    public PageResult list(int page, int size) {
        var result = PageResult.from(mapper.list(PageResult.request(page, size)));
        for (Row row : result.items()) {
            var answers = new LinkedHashMap<String, String>();
@@read@@
            row.put("answers", answers);
        }
        return result;
    }

    @Override
    @Transactional
    public Map<String, Long> add(GeneratedRecordRequest input, Actor actor) {
        var key = new GeneratedId();
        var values = GeneratedValues.bind(fields, input.answers());
        Problem.changed(mapper.add(key, values, actor.id(), db.now()));
        db.audit(actor, "新增记录", TITLE + " #" + key.getId());
        return Map.of("id", key.getId());
    }

    @Override
    @Transactional
    public void update(long id, GeneratedRecordRequest input, Actor actor) {
        var values = GeneratedValues.bind(fields, input.answers());
        Problem.changed(mapper.edit(values, id, input.rev()));
        db.audit(actor, "修改记录", TITLE + " #" + id);
    }

    @Override
    @Transactional
    public void delete(long id, int rev, Actor actor) {
        Problem.changed(mapper.remove(id, rev));
        db.audit(actor, "删除记录", TITLE + " #" + id);
    }
}
