package com.socialpublisher.cloud;

import com.socialpublisher.cloud.impl.config.AppProperties;
import com.socialpublisher.cloud.impl.config.HttpProperties;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties({AppProperties.class, HttpProperties.class, UploadProperties.class})
@EnableScheduling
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
