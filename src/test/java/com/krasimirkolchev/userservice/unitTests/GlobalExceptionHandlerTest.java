package com.krasimirkolchev.userservice.unitTests;

import com.krasimirkolchev.userservice.exception.GlobalExceptionHandler;
import com.krasimirkolchev.userservice.exception.UserAlreadyExistException;
import com.krasimirkolchev.userservice.exception.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleUserNotFound_shouldReturnNotFoundProblemDetail() {
        UserNotFoundException exception = new UserNotFoundException("User not found");
        ProblemDetail result = handler.handleUserNotFound(exception);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(result.getTitle()).isEqualTo("User Not Found");
        assertThat(result.getDetail()).isEqualTo("User not found");
        assertNotNull(result.getProperties());
        assertThat(result.getProperties().containsKey("timestamp"));
    }

    @Test
    void handleUserAlreadyExist_shouldReturnConflictProblemDetail() {
        UserAlreadyExistException exception = new UserAlreadyExistException("Username already exist");
        ProblemDetail result = handler.handleUserAlreadyExist(exception);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(result.getTitle()).isEqualTo("User Already Exist");
        assertThat(result.getDetail()).isEqualTo("Username already exist");
        assertNotNull(result.getProperties());
        assertThat(result.getProperties().containsKey("timestamp"));
    }

    @Test
    void handleValidation_shouldReturnBadRequestWithErrors() {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(
                new FieldError("request", "username", "must not be blank"));

        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(null, bindingResult);

        ProblemDetail result = handler.handleValidation(exception);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(result.getTitle()).isEqualTo("Validation Failed");
        assertThat(result.getProperties()).containsKey("errors");
        assertThat(result.getProperties().get("errors"))
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("username", "must not be blank");
    }

    @Test
    void handleInvalidJson_shouldReturnBadRequestWithErrors() {
        //TODO
    }

    @Test
    void handleRuntimeException_shouldReturnInternalServerError() {
        RuntimeException exception = new RuntimeException("Unexpected failure");

        ProblemDetail result = handler.handleRuntimeException(exception);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(result.getTitle()).isEqualTo("Internal Server Error");
        assertThat(result.getDetail()).isEqualTo("Unexpected failure");
        assertThat(result.getProperties()).containsKey("timestamp");
    }

    @Test
    void handleException_shouldReturnUnexpectedError() {
        Exception exception = new Exception("Unknown error");

        ProblemDetail result = handler.handleException(exception);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(result.getTitle()).isEqualTo("Unexpected Error");
        assertThat(result.getDetail()).isEqualTo("Unknown error");
        assertThat(result.getProperties()).containsKey("timestamp");

    }
}