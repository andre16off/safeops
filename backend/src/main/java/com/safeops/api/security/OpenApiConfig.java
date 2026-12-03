package com.safeops.api.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Datos de la documentación Swagger y el botón "Authorize" para pegar el token JWT.
// Pasos: POST /api/auth/login, copiar el "token" de la respuesta y pegarlo en Authorize.
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA_JWT = "bearerAuth";

    @Bean
    public OpenAPI safeOpsOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("SafeOps API")
                        .version("1.0")
                        .description("API REST de gestión de riesgos operacionales: áreas, riesgos, "
                                + "tratamiento con evidencias, inspecciones, incidentes y acciones "
                                + "preventivas. Usa JWT: inicia sesión en /api/auth/login y pega "
                                + "el token en Authorize."))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT,
                        new SecurityScheme()
                                .name(ESQUEMA_JWT)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
