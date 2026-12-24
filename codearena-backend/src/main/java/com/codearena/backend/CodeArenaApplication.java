package com.codearena.backend;

import com.codearena.backend.config.AiProperties;
import com.codearena.backend.config.BootstrapAdminProperties;
import com.codearena.backend.config.ExecutionProperties;
import com.codearena.backend.config.JwtProperties;
import com.codearena.backend.config.SecurityProperties;
import com.codearena.backend.config.SeedProperties;
import com.codearena.backend.config.UiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
    JwtProperties.class,
    SecurityProperties.class,
    BootstrapAdminProperties.class,
    SeedProperties.class,
    ExecutionProperties.class,
    AiProperties.class,
    UiProperties.class
})
public class CodeArenaApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodeArenaApplication.class, args);
    }
}
