package cn.shuxiang.room.generated;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.dto.PageResult;


import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** 生成模块 @@module@@，读写 @@table@@。接入项目时请为目标角色分配相应的业务权限。 */
@RestController
@RequestMapping("/api/generated/@@module@@")
@PreAuthorize("hasAuthority('code.generate')")
public class @@class@@Controller {

    private final @@class@@Service service;
    public @@class@@Controller(@@class@@Service service) { this.service=service; }

    /** answers 是填写的内容，rev 是页面打开时的版本号。 */
    public record Input(Integer rev, Map<String,String> answers) {}

    @GetMapping
    public PageResult list(@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="10") int size) {
        return service.list(page,size);
    }

    @PostMapping
    public Map<String,Long> add(@RequestBody Input input, @AuthenticationPrincipal Actor actor) {
        return service.add(input,actor);
    }

    @PutMapping("/{id}")
    public void update(@PathVariable long id,@RequestBody Input input,@AuthenticationPrincipal Actor actor) {
        service.update(id,input,actor);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable long id,@RequestParam int rev,@AuthenticationPrincipal Actor actor) {
        service.delete(id,rev,actor);
    }
}
