package com.airport.ridepooling.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Airport Ride Pooling API")
                        .version("1.0.0")
                        .description("Smart Airport Ride Pooling Backend System - " +
                                   "Groups passengers into shared cabs while optimizing routes and pricing")
                        .contact(new Contact()
                                .name("Airport Ride Pooling Team")
                                .email("support@airport-ridepooling.com"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")));
    }
}
