package com.krasimirkolchev.userservice.unitTests;

import com.krasimirkolchev.userservice.dto.UserResponse;
import com.krasimirkolchev.userservice.mapper.UserMapper;
import com.krasimirkolchev.userservice.persistence.User;
import org.junit.jupiter.api.Test;

import static com.krasimirkolchev.userservice.common.UserTestsCommon.*;
import static com.krasimirkolchev.userservice.common.UserTestsCommon.createUser;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

class UserMapperTest {
    private final UserMapper userMapper = new UserMapper();

    @Test
    void toResponse_shouldMapUserToUserResponse() {
        User user = createUser(true);

        UserResponse response = userMapper.toResponse(user);

        assertThat(response.id()).isEqualTo(USER_ID);
        assertThat(response.username()).isEqualTo(USERNAME);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.firstName()).isEqualTo(FIRST_NAME);
        assertThat(response.lastName()).isEqualTo(LAST_NAME);
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.updatedAt()).isEqualTo(UPDATED_AT);
    }
}