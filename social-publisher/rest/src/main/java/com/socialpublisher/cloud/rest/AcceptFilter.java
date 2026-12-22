package com.socialpublisher.cloud.rest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** A client that accepts application/json also gets our errors, which are application/problem+json. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AcceptFilter extends OncePerRequestFilter {
    static final String PROBLEM = "application/problem+json";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains("application/json") && !accept.contains(PROBLEM)) {
            String widened = accept + ", " + PROBLEM;
            request = new HttpServletRequestWrapper(request) {
                @Override
                public String getHeader(String name) {
                    return "Accept".equalsIgnoreCase(name) ? widened : super.getHeader(name);
                }

                @Override
                public Enumeration<String> getHeaders(String name) {
                    return "Accept".equalsIgnoreCase(name) ? Collections.enumeration(java.util.List.of(widened)) : super.getHeaders(name);
                }
            };
        }
        chain.doFilter(request, response);
    }
}
