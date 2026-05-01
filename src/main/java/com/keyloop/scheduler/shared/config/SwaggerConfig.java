package com.keyloop.scheduler.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Keyloop Service Scheduler API")
                        .version("1.0")
                        .description("Dealership appointment scheduling system with double-booking prevention"));
    }
}
