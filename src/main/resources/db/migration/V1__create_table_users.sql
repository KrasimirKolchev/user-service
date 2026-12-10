CREATE TABLE `users` (
    `id`              VARCHAR(36) PRIMARY KEY,
    `keycloak_id`     VARCHAR(36) NOT NULL,
    `username`        VARCHAR(50) UNIQUE NOT NULL,
    `email`           VARCHAR(50) UNIQUE NOT NULL,
    `first_name`      VARCHAR(50) NOT NULL,
    `last_name`       VARCHAR(50) NOT NULL,
    `created_at`      DATETIME(6) NOT NULL,
    `updated_at`      DATETIME(6) NOT NULL,
    `deleted`         BOOLEAN NOT NULL,

    CONSTRAINT `uk_user_username` UNIQUE(`username`),
    CONSTRAINT `uk_user_email` UNIQUE(`email`)
);