package com.socialpublisher;

import com.socialpublisher.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class SocialPublisherApplication {
    public static void main(String[] args) {
        SpringApplication.run(SocialPublisherApplication.class, args);
    }
}
