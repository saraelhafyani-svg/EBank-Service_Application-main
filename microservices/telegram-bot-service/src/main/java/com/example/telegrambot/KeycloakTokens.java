package com.example.telegrambot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.Instant;

/** Access token of the bot's own Keycloak account (client credentials), reused until it expires. */
@Component
public class KeycloakTokens {
    private final RestClient http = RestClient.create();
    private final String url;
    private final String clientId;
    private final String secret;
    private String token;
    private Instant expires = Instant.MIN;

    public KeycloakTokens(@Value("${ebank.keycloak.token-url}") String url,
                          @Value("${ebank.keycloak.client-id}") String clientId,
                          @Value("${ebank.keycloak.client-secret}") String secret) {
        this.url = url;
        this.clientId = clientId;
        this.secret = secret;
    }

    public synchronized String get() {
        if (Instant.now().isBefore(expires)) return token;
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", secret);
        JsonNode answer = http.post().uri(url).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(JsonNode.class);
        token = answer.path("access_token").asString();
        // Renewed 30 seconds early, so a token never expires during a call
        expires = Instant.now().plusSeconds(answer.path("expires_in").asLong(60) - 30);
        return token;
    }
}
