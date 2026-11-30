package com.example.oftbackend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI oftAppOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("OftApp - API Clínica")
                .description("API proxy segura hacia InsForge/PostgreSQL y microservicios propios de OftApp")
                .version("1.0.0")
                .contact(new Contact().name("Equipo OftApp")));
    }
}
