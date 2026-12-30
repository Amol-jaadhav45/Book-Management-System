package com.bookstore.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Maps /images/** directly to the project's root ./images/ folder so images
 * pasted from File Explorer appear live on the website without rebuilding.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path imagesDir = Paths.get("images").toAbsolutePath().normalize();
        String fileUri = imagesDir.toUri().toString();
        registry.addResourceHandler("/images/**")
                .addResourceLocations(fileUri)
                .setCacheControl(CacheControl.noCache());
    }
}
