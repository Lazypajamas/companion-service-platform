package com.hzb.tutoring;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiSecurityIntegrationTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:security;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    }

    @Autowired
    TestRestTemplate rest;

    @Test
    void publicEndpointWorksAndRolesAreProtected() {
        assertThat(rest.getForEntity("/api/public/meta", JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(rest.getForEntity("/api/parent/children", JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<JsonNode> registration = rest.postForEntity(
                "/api/auth/register",
                Map.of(
                        "username", "api_parent",
                        "password", "Parent123!",
                        "displayName", "接口测试家长",
                        "role", "PARENT"
                ),
                JsonNode.class
        );
        assertThat(registration.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = registration.getBody().path("data").path("token").asText();
        assertThat(token).isNotBlank();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> child = new HttpEntity<>(
                Map.of("name", "中文接口测试", "gradeBand", "JUNIOR", "notes", "UTF-8 内容正常"),
                headers
        );
        ResponseEntity<JsonNode> created = rest.exchange(
                "/api/parent/children", HttpMethod.POST, child, JsonNode.class
        );
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(created.getBody().path("data").path("name").asText()).isEqualTo("中文接口测试");

        ResponseEntity<JsonNode> forbidden = rest.exchange(
                "/api/admin/dashboard", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class
        );
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}

