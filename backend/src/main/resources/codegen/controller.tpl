package cn.shuxiang.room.generated;
import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.generator.GeneratedRecordRequest;
import cn.shuxiang.room.generated.service.@@class@@Service;
import cn.shuxiang.room.security.Actor;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** 生成模块 @@module@@，读写 @@table@@。接入项目时请为目标角色分配相应的业务权限。 */
@RestController
@RequestMapping("/api/generated/@@module@@")
@PreAuthorize("hasAuthority('code.generate')")
public class @@class@@Controller {

    /** 调用生成模块的业务服务处理请求。 */
    private final @@class@@Service service;

    public @@class@@Controller(@@class@@Service service) {
        this.service = service;
    }

    @GetMapping
    public Result<PageResult> list(@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="10") int size) {
        return Result.success(service.list(page,size));
    }

    @PostMapping
    public Result<Map<String,Long>> add(@RequestBody GeneratedRecordRequest input, @AuthenticationPrincipal Actor actor) {
        return Result.success(service.add(input,actor));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable long id,@RequestBody GeneratedRecordRequest input,@AuthenticationPrincipal Actor actor) {
        service.update(id,input,actor);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable long id,@RequestParam int rev,@AuthenticationPrincipal Actor actor) {
        service.delete(id,rev,actor);
        return Result.success();
    }
}
