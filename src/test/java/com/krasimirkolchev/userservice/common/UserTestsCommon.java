package com.krasimirkolchev.userservice.common;

import com.krasimirkolchev.userservice.dto.CreateUserRequest;
import com.krasimirkolchev.userservice.dto.UpdateUserRequest;
import com.krasimirkolchev.userservice.persistence.User;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

public class UserTestsCommon {

    private UserTestsCommon() {
    }

    public static final String USER_ID = "user-id";
    public static final String KEYCLOAK_ID = "keycloak-id";
    public static final String USERNAME = "testUser";
    public static final String EMAIL = "testUser@test.com";
    public static final String FIRST_NAME = "John";
    public static final String LAST_NAME = "Doe";
    public static final String PASSWORD = "password123";

    public static final Instant CREATED_AT = Instant.parse("2026-01-01T10:00:00Z");
    public static final Instant UPDATED_AT = Instant.parse("2026-01-01T10:00:00Z");


    public static int getRandom() {
        return (int) ((Math.random() * (10000 - 99000)) + 10000);
    }

    public static User createUser(boolean withId) {
        User user = new User(
                KEYCLOAK_ID,
                USERNAME,
                EMAIL,
                FIRST_NAME,
                LAST_NAME,
                CREATED_AT,
                UPDATED_AT
        );

        if (withId) {
            user.setId(USER_ID);
        }

        return user;
    }

    public static CreateUserRequest createUserRequest() {
        return new CreateUserRequest(
                USERNAME + getRandom(),
                PASSWORD,
                FIRST_NAME,
                LAST_NAME,
                USERNAME + getRandom() + EMAIL
        );
    }

    public static UpdateUserRequest updateUserRequest() {
        return new UpdateUserRequest(
                "UpdatedJohn",
                "UpdatedDoe",
                "updated@test.com"
        );
    }

    public static SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwt() {
        return jwt()
                .jwt(jwt -> jwt
                        .subject(KEYCLOAK_ID)
                        .claim("realm_access",
                                Map.of(
                                        "roles",
                                        List.of("ADMIN")
                                ))
                );
    }

    public static SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor userJwt() {
        return jwt()
                .jwt(jwt -> jwt
                        .subject(KEYCLOAK_ID)
                        .claim("realm_access",
                                Map.of(
                                        "roles",
                                        List.of("USER")
                                ))
                );
    }
}
