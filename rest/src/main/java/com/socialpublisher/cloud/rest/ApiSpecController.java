package com.socialpublisher.cloud.rest;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Serves the API contract kept in the rest-base module. */
@Hidden
@RestController
public class ApiSpecController {
    @GetMapping(value = "/social-publisher.yaml", produces = "application/yaml")
    public Resource spec() {
        return new ClassPathResource("social-publisher.yaml");
    }
}
