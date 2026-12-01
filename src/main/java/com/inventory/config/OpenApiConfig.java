package com.inventory.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI inventoryOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Inventory Management & Stock Tracking System API")
                        .description("REST API for managing products, categories, suppliers, real-time inventory, stock-in/stock-out operations, purchase orders, stock movement history, and low-stock alerts.")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Shrishail Herakal")
                                .email("shrishail7.xworkz@gmail.com"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")));
    }
}
