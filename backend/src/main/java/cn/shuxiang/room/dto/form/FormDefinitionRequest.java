package cn.shuxiang.room.dto.form;


import cn.shuxiang.room.service.FormSchema.Field;

import jakarta.validation.constraints.*;

import java.util.*;

/** fields 定义控件及校验规则，flowId 为空时直接收集。published 决定是否接受填报。 */
public record FormDefinitionRequest(
        @NotBlank @Size(max = 60) String name,
        @Size(max = 400) String description,
        List<Field> fields,
        Long flowId,
        boolean published,
        Integer rev) {}
