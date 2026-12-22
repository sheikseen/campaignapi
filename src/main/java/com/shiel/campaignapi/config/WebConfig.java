package com.shiel.campaignapi.config;

import java.time.Duration;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.MultipartConfigFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.util.unit.DataSize;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig {

	/** Set here instead of in application.properties, which is not in git. Spring's own limit is 1 MB. */
	@Bean
	public MultipartConfigElement multipartConfig() {
		MultipartConfigFactory limits = new MultipartConfigFactory();
		limits.setMaxFileSize(DataSize.ofMegabytes(5));
		limits.setMaxRequestSize(DataSize.ofMegabytes(6));
		return limits.createMultipartConfig();
	}
	
	@Bean  
	    public WebMvcConfigurer corsConfigurer(@Value("${UPLOAD_DIR:uploads}") String uploadDir) {
	        return new WebMvcConfigurer() {
	            /** Images saved by ImageService. Every upload gets a new name, so browsers may keep them. */
	            @Override
	            public void addResourceHandlers(ResourceHandlerRegistry registry) {
	                registry.addResourceHandler("/images/*")
	                        .addResourceLocations(new FileSystemResource(uploadDir + "/"))
	                        .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic());
	            }

	            @Override
	            public void addCorsMappings(CorsRegistry registry) {
	                registry.addMapping("/**") 
	                        .allowedOrigins("*") 
	                        .allowedMethods("GET", "POST", "PUT", "DELETE") 
	                        .allowedHeaders("*");                
	            }
	        };
	    }
}
