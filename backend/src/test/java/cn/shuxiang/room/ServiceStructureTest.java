package cn.shuxiang.room;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/** 检查服务接口、实现类和控制器的依赖方向，新增服务时也会自动检查。 */
class ServiceStructureTest {
    private static final String SERVICE = "cn.shuxiang.room.service";
    private static final String IMPLEMENTATION = SERVICE + ".impl";

    /** 每个服务实现只注入自己的业务 Mapper。 */
    @Test
    void eachServiceUsesItsMatchingMapper() throws Exception {
        String root = "cn.shuxiang.room.mapper";
        var mappers = classesIn(root);
        var services = classesIn(IMPLEMENTATION);
        assertThat(mappers).hasSameSizeAs(services);
        for (var service : services) {
            var name = service.getSimpleName().replaceFirst("ServiceImpl$", "Mapper");
            var expected = Class.forName(root + "." + name);
            assertThat(mappers).contains(expected);
            assertThat(expected.isInterface()).isFalse();
            assertThat(Modifier.isAbstract(expected.getModifiers())).isFalse();
            var dependencies =
                    java.util.Arrays.stream(service.getDeclaredConstructors())
                            .flatMap(c -> java.util.Arrays.stream(c.getParameterTypes()))
                            .filter(type -> type.getPackageName().startsWith(root))
                            .map(Class::getName)
                            .toList();
            assertThat(dependencies).as(service.getName()).containsExactly(expected.getName());
        }
    }

    /** service 只放接口，每个接口在 impl 中有一个同名加 Impl 后缀的实现。 */
    @Test
    void serviceInterfacesAndImplementationsMatch() throws Exception {
        var contracts = classesIn(SERVICE);
        var implementations = classesIn(IMPLEMENTATION);
        assertThat(contracts).isNotEmpty();
        assertThat(implementations).hasSameSizeAs(contracts);
        for (Class<?> contract : contracts) {
            assertThat(contract.isInterface()).as(contract.getName()).isTrue();
            assertThat(contract.getSimpleName()).endsWith("Service");
            for (var method : contract.getDeclaredMethods()) {
                assertThat(Modifier.isAbstract(method.getModifiers()))
                        .as(method.toString())
                        .isTrue();
            }
            Class<?> implementation =
                    Class.forName(IMPLEMENTATION + "." + contract.getSimpleName() + "Impl");
            assertThat(implementations).contains(implementation);
            assertThat(contract.isAssignableFrom(implementation))
                    .as(implementation.getName())
                    .isTrue();
            assertThat(implementation.isAnnotationPresent(Service.class))
                    .as(implementation.getName())
                    .isTrue();
        }
    }

    /** 控制器使用构造方法注入服务接口。 */
    @Test
    void controllersDependOnServiceInterfaces() throws Exception {
        var controllers = classesIn("cn.shuxiang.room.controller");
        assertThat(controllers).isNotEmpty();
        for (Class<?> controller : controllers) {
            for (var constructor : controller.getDeclaredConstructors()) {
                for (Class<?> type : constructor.getParameterTypes()) {
                    if (type.getPackageName().startsWith(SERVICE)) {
                        assertThat(type.isInterface())
                                .as(controller.getSimpleName() + " -> " + type.getName())
                                .isTrue();
                    }
                }
            }
        }
    }

    /** 只读取指定包的顶层类型，避免把子包里的实现类误当成服务接口。 */
    private List<Class<?>> classesIn(String packageName) throws Exception {
        var resolver = new PathMatchingResourcePatternResolver();
        var result = new ArrayList<Class<?>>();
        String pattern = "classpath*:" + packageName.replace('.', '/') + "/*.class";
        for (var file : resolver.getResources(pattern)) {
            String name = file.getFilename();
            if (name == null || name.contains("$") || name.equals("package-info.class")) {
                continue;
            }
            result.add(
                    Class.forName(
                            packageName
                                    + "."
                                    + name.substring(0, name.length() - ".class".length())));
        }
        return result;
    }
}
