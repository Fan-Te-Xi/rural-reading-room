package cn.shuxiang.room;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Spring Boot 后端启动入口。应用扫描本包及其子包，自动装配控制器、权限校验、数据库连接和迁移。 账号由 app_user 和 app_role 提供，因此排除框架自带的默认用户配置。
 */
@SpringBootApplication(
        exclude =
                org.springframework.boot.autoconfigure.security.servlet
                        .UserDetailsServiceAutoConfiguration.class)
public class RoomApplication {
    /** IDEA 的后端运行配置从这里启动，监听地址、端口和数据库由 application.yml 与环境变量决定。 */
    public static void main(String[] args) {
        SpringApplication.run(RoomApplication.class, args);
    }

    /** 为整个书屋提供同一时钟。到期日、签到时间和工作台统计使用相同的业务时区。 */
    @Bean
    Clock roomClock(@Value("${room.zone}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
