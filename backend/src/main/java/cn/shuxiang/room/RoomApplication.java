package cn.shuxiang.room;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;
import java.time.ZoneId;

/**
 * 启动后端时从 main 方法开始。{@code @SpringBootApplication} 让 Spring
 * 扫描当前包及子包，找到控制器、业务类和数据访问类。系统使用自己的账号和角色表，因此关闭框架自带的默认用户配置。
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

    /**
     * {@code @Bean} 把返回的时钟交给 Spring 统一管理。{@code @Value} 从配置中读取书屋时区，确保借阅到期日、签到时间和工作台统计使用同一天。
     */
    @Bean
    Clock roomClock(@Value("${room.zone}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
