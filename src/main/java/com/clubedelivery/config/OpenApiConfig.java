package com.clubedelivery.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    // Nome do esquema de seguranca, referenciado por @SecurityRequirement nos controllers.
    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI clubeDeliveryOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Clube Delivery API")
                        .description("API do clube de promoções para plataforma de entregas")
                        .version("0.5.0"))
                .components(new Components().addSecuritySchemes(BEARER_AUTH,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Faça login em /api/auth/login e cole aqui apenas o accessToken.")));
    }
}
