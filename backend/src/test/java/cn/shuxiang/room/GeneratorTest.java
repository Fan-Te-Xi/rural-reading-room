package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import cn.shuxiang.room.common.PlusSql;
import cn.shuxiang.room.common.RoomSupport;
import cn.shuxiang.room.config.MybatisPlusConfig;
import cn.shuxiang.room.dto.PageResult;
import cn.shuxiang.room.dto.Result;
import cn.shuxiang.room.dto.form.FormFieldDTO;
import cn.shuxiang.room.dto.generator.GeneratedRecordRequest;
import cn.shuxiang.room.security.Actor;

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
    @Autowired cn.shuxiang.room.service.AuthService auth;
    @Autowired SqlSession sessionTemplate;
    @Autowired PlusSql sql;

    Map<String, Object> spec(String module, String key) {
        var fields =
                List.of(
                        new FormFieldDTO(
                                key, "姓名 </script> \"@@title@@\"", "text", true, List.of()),
                        new FormFieldDTO("donatedOn", "日期", "date", true, List.of()),
                        new FormFieldDTO("bookCount", "册数", "integer", true, List.of()),
                        new FormFieldDTO("fee", "金额", "decimal", false, List.of()),
                        new FormFieldDTO("kind", "书目", "select", false, List.of("自费", "公益")),
                        new FormFieldDTO("sent", "是否发货", "checkbox", false, List.of()));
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
        String root = "backend/src/main/java/cn/shuxiang/room/generated/";
        assertThat(files)
                .hasSize(8)
                .containsKeys(
                        root + "service/TestDonationsService.java",
                        root + "service/impl/TestDonationsServiceImpl.java");
        assertThat(files.get(root + "entity/TestDonationsEntity.java"))
                .contains("/** 册数 */", "/** 是否发货 */", "姓名 &lt;/script&gt;", "记录创建时间");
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
                                dir.resolve("TestDonationsEntity.java").toString(),
                                dir.resolve("TestDonationsService.java").toString(),
                                dir.resolve("TestDonationsServiceImpl.java").toString(),
                                dir.resolve("TestDonationsMapper.java").toString()))
                .isZero();
        db.update(files.get("sql/create_ext_test_donations.sql"));
        try (var loader =
                new URLClassLoader(new URL[] {dir.toUri().toURL()}, getClass().getClassLoader())) {
            var cl = loader.loadClass("cn.shuxiang.room.generated.TestDonationsController");
            var input = GeneratedRecordRequest.class;
            var mapping = loader.loadClass("cn.shuxiang.room.mapper.generated.TestDonationsMapper");
            assertThat(mapping.isInterface()).isFalse();
            // 测试时才编译出新实体，手动补上启动时的注册步骤。
            var entity = loader.loadClass("cn.shuxiang.room.generated.entity.TestDonationsEntity");
            MybatisPlusConfig.registerEntity(sessionTemplate.getConfiguration(), entity);
            var mapper = mapping.getConstructor(PlusSql.class).newInstance(sql);
            var service =
                    loader.loadClass("cn.shuxiang.room.generated.service.TestDonationsService");
            var implementation =
                    loader.loadClass(
                            "cn.shuxiang.room.generated.service.impl.TestDonationsServiceImpl");
            assertThat(service.isInterface()).isTrue();
            assertThat(service.isAssignableFrom(implementation)).isTrue();
            assertThat(
                            implementation.isAnnotationPresent(
                                    org.springframework.stereotype.Service.class))
                    .isTrue();
            var impl =
                    implementation
                            .getConstructor(RoomSupport.class, mapping)
                            .newInstance(support, mapper);
            var component = cl.getConstructor(service).newInstance(impl);
            var account = db.one("select id,auth_version from app_user where username='admin'");
            var actor = auth.restore(account.id(), account.num("authVersion"));
            var body =
                    new GeneratedRecordRequest(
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
            var added =
                    (Result<?>)
                            cl.getMethod("add", input, Actor.class).invoke(component, body, actor);
            assertThat(added.code()).isEqualTo(200);
            var id = ((Map<?, ?>) added.data()).get("id");
            var list =
                    (Result<?>) cl.getMethod("list", int.class, int.class).invoke(component, 1, 10);
            var result = (PageResult) list.data();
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
