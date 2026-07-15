package com.bd.threadora.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes interactive API docs at /swagger-ui.html (and raw spec at /v3/api-docs).
 * Both paths are public in SecurityConfig so the docs page itself loads without a token -
 * but every "try it out" call still needs a real JWT, entered once via the padlock icon.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI ecommerceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("E-commerce Backend API")
                        .description("REST API for a single-vendor e-commerce site: catalog, cart, "
                                + "checkout, SSLCommerz payments, and admin reporting.")
                        .version("v1.0")
                        .contact(new Contact().name("Unisoft").email("support@example.com")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME_NAME, new SecurityScheme()
                                .name(BEARER_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste the token returned from /api/auth/login (without the word 'Bearer')")));
    }
}
