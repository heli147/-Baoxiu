package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 宿舍报修与工单调度系统（DormCare）的启动入口。
 *
 * <p>@SpringBootApplication 开启了自动配置与组件扫描，会扫描 com.example 包下的
 * Controller / Service / Mapper 等组件，并启动内嵌 Tomcat 提供 HTTP 服务。</p>
 */
@SpringBootApplication
@EnableScheduling
public class RepairApplication {
    /**
     * 应用程序主方法：把控制权交给 Spring Boot 启动流程。
     *
     * @param args 命令行参数（本系统未额外使用）
     */
    public static void main(String[] args) {
        SpringApplication.run(RepairApplication.class, args);
    }
}
