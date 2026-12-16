package com.socialpublisher.cloud;

import com.socialpublisher.cloud.impl.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class SocialPublisherApplication extends SpringBootServletInitializer {

    /** Entry point when the WAR is deployed to Tomcat. */
    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(SocialPublisherApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(SocialPublisherApplication.class, args);
    }
}
