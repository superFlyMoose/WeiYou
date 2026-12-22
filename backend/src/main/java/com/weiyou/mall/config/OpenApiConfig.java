package com.weiyou.mall.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档配置，启动后访问 http://localhost:28020/swagger-ui.html。
 *
 * 按路径分成 C 端 /api/c/** 和 B 端 /api/b/** 两组；声明 bearerAuth 方案对应
 * Authorization: Bearer &lt;token&gt;，在页面上点 Authorize 填入 accessToken 就能调试需要登录的接口。
 */
@Configuration
public class OpenApiConfig {

    /** 安全方案名，须与后端令牌解析头一致 */
    private static final String SECURITY_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI weiyouOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("weiyou-mall API 文档")
                        .description("weiyou 商城后端接口（C端消费者商城 + B端商家后台）。\n"
                                + "调试需登录接口：点击右上角 Authorize，填入登录返回的 accessToken（后端解析 Authorization: Bearer <token>）。")
                        .version("v1.0.0"))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("登录接口返回的 accessToken，调用时以 Bearer <token> 形式携带")));
    }

    @Bean
    public GroupedOpenApi cApi() {
        return GroupedOpenApi.builder().group("C端商城").pathsToMatch("/api/c/**").build();
    }

    @Bean
    public GroupedOpenApi bApi() {
        return GroupedOpenApi.builder().group("B端管理").pathsToMatch("/api/b/**").build();
    }
}
