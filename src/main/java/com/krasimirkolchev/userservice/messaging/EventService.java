package com.krasimirkolchev.userservice.messaging;

import com.krasimirkolchev.userservice.persistence.User;

public interface EventService {
    void publishUserCreated(User user);

    void publishRoleChanged(User user, String role);

    void publishUserDeleted(User user);
}
