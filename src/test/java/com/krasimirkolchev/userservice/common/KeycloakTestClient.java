package com.krasimirkolchev.userservice.common;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

public class KeycloakTestClient {
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String tokenUrl;

    public KeycloakTestClient(String serverUrl, ObjectMapper objectMapper) {
        this.httpClient = HttpClient.newHttpClient();
        this.objectMapper = objectMapper;
        this.tokenUrl = serverUrl + "/realms/fintech-test/protocol/openid-connect/token";
    }

    public String loginAdmin() throws Exception {
        String form =
                "client_id=fintech-backend" +
                        "&client_secret=SAPqBqZlzbIDAtQ9yBwOgan7JjqKvfDf" +
                        "&grant_type=password" +
                        "&username=admin" +
                        "&password=password";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(tokenUrl))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IllegalStateException(
                    "Failed to authenticate admin. Status: "
                            + response.statusCode()
                            + " body: "
                            + response.body()
            );
        }

        Map<String, Object> tokenResponse = objectMapper.readValue(response.body(), Map.class);

        return (String) tokenResponse.get("access_token");
    }
}