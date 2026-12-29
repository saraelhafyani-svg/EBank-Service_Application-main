package com.example.ebankservice;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Configuration
public class FeignConfig {
    /** Forwards the caller's token, so customer-service applies the same user's roles. */
    @Bean
    RequestInterceptor tokenRelay() {
        return request -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth)
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.getToken().getTokenValue());
        };
    }
}
