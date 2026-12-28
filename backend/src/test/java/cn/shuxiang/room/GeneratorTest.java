package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.security.Actor;
import cn.shuxiang.room.service.FormSchema;

import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipInputStream;

import javax.tools.ToolProvider;

/** 检查生成器的权限、输入校验以及下载的源码能否编译并访问测试库。 */
class GeneratorTest extends ApiSupport {
    @TempDir Path dir;
    @Autowired RoomSupport support;
    @Autowired SqlSession sessionTemplate;

    Map<String, Object> spec(String module, String key) {
        var fields =
                List.of(
                        new FormSchema.Field(
                                key, "姓名 </script> \"@@title@@\"", "text", true, List.of()),
                        new FormSchema.Field("donatedOn", "日期", "date", true, List.of()),
                        new FormSchema.Field("bookCount", "册数", "integer", true, List.of()),
                        new FormSchema.Field("fee", "金额", "decimal", false, List.of()),
                        new FormSchema.Field("kind", "书目", "select", false, List.of("自费", "公益")),
                        new FormSchema.Field("sent", "是否发货", "checkbox", false, List.of()));
        return Map.of("title", "捐书登记", "module", module, "fields", fields);
    }

    /** 拒绝不符合命名规则的模块及无生成权限的用户。 */
    @Test
    void invalidNamesAndNonDeveloperAreBlocked() throws Exception {
        String path = "/api/generator/preview";
        var s = login("admin");
        call(s, post(path), spec("../bad", "name"), 400);
        call(s, post(path), spec("test", "id"), 400);
        call(s, post(path), spec("test", "bad-name"), 400);
        call(login("volunteer"), post(path), spec("test", "name"), 403);
    }

    /** 提取生成的源码和 SQL，在独立测试环境验证编译、建表及数据读写。 */
    @Test
    void downloadCompilesAndRunsAgainstDatabase() throws Exception {
        var session = login("admin");
        var response =
                mvc.perform(
                                post("/api/generator/download")
                                        .with(csrf())
                                        .session(session)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(db.encode(spec("test_donations", "donorName"))))
                        .andReturn()
                        .getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        var files = new HashMap<String, String>();
        try (var zip =
                new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry())
                files.put(
                        entry.getName(),
                        new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
        assertThat(files).hasSize(6);
        assertThat(files.get("frontend/src/views/TestDonationsView.vue"))
                .doesNotContain("姓名 </script>");
        String file = "TestDonationsController.java";
        Path source = dir.resolve(file);
        for (var f : files.entrySet())
            if (f.getKey().endsWith(".java"))
                Files.writeString(dir.resolve(Path.of(f.getKey()).getFileName()), f.getValue());
        var compiler = ToolProvider.getSystemJavaCompiler();
        assertThat(
                        compiler.run(
                                null,
                                null,
                                null,
                                "-proc:none",
                                "-encoding",
                                "UTF-8",
                                "-classpath",
                                System.getProperty(
                                        "surefire.test.class.path",
                                        System.getProperty("java.class.path")),
                                "-d",
                                dir.toString(),
                                source.toString(),
                                dir.resolve("TestDonationsService.java").toString(),
                                dir.resolve("TestDonationsMapper.java").toString()))
                .isZero();
        db.update(files.get("sql/create_ext_test_donations.sql"));
        try (var loader =
                new URLClassLoader(new URL[] {dir.toUri().toURL()}, getClass().getClassLoader())) {
            var cl = loader.loadClass("cn.shuxiang.room.generated.TestDonationsController");
            var input = loader.loadClass(cl.getName() + "$Input");
            var mapping = loader.loadClass("cn.shuxiang.room.mapper.generated.TestDonationsMapper");
            sessionTemplate.getConfiguration().addMapper(mapping);
            var service = loader.loadClass("cn.shuxiang.room.generated.TestDonationsService");
            var impl =
                    service.getConstructor(RoomSupport.class, mapping)
                            .newInstance(support, sessionTemplate.getMapper(mapping));
            var component = cl.getConstructor(service).newInstance(impl);
            var actor = Actor.from(db.one(Actor.QUERY + " and u.username='admin'"));
            var body =
                    input.getConstructor(Integer.class, Map.class)
                            .newInstance(
                                    0,
                                    Map.of(
                                            "donorName",
                                            "青禾",
                                            "donatedOn",
                                            "2026-05-10",
                                            "bookCount",
                                            "15",
                                            "fee",
                                            "35.25",
                                            "kind",
                                            "公益",
                                            "sent",
                                            "true"));
            var id =
                    ((Map<?, ?>)
                                    cl.getMethod("add", input, Actor.class)
                                            .invoke(component, body, actor))
                            .get("id");
            var result =
                    (PageResult)
                            cl.getMethod("list", int.class, int.class).invoke(component, 1, 10);
            assertThat(result.total()).isOne();
            assertThat(result.items().get(0).get("answers").toString())
                    .contains("donorName=青禾", "bookCount=15", "sent=true");
            cl.getMethod("update", long.class, input, Actor.class)
                    .invoke(component, id, body, actor);
            assertThat(db.count("select rev from ext_test_donations where id=?", id)).isOne();
            cl.getMethod("delete", long.class, int.class, Actor.class)
                    .invoke(component, id, 1, actor);
            assertThat(db.count("select count(*) from ext_test_donations")).isZero();
        } finally {
            db.update("drop table ext_test_donations");
        }
    }
}
