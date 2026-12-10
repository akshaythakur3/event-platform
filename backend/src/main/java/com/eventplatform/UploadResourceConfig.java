package com.eventplatform;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

@Configuration
class UploadResourceConfig implements WebMvcConfigurer {
    private final String location;

    UploadResourceConfig(@Value("${app.upload-dir:./uploads}") String uploadDir) {
        String path = Path.of(uploadDir).toAbsolutePath().normalize().toUri().toString();
        location = path.endsWith("/") ? path : path + "/";
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
