package ru.practicum.shareit.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorHandlerTests {
    private final ErrorHandler handler = new ErrorHandler();

    @ParameterizedTest
    @CsvSource({
            "23505,uq_user_email_key,409,Email is already in use",
            "23503,fk_items_request,409,Referenced data has changed",
            "23506,fk_items_request,409,Referenced data has changed",
            "23514,ck_booking_dates,400,Invalid data",
            "23505,other_unique_index,500,Internal server error"
    })
    void translatesDatabaseConstraintWithoutLeakingSql(String state, String constraint, int status, String message) {
        var violation = new ConstraintViolationException("driver detail", new SQLException("detail", state), constraint);
        var response = handler.handleIntegrityViolation(new DataIntegrityViolationException("SQL detail", violation));
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(response.getBody()).isEqualTo(Map.of("error", message));
    }

    @Test
    void recognizesLengthViolationInNestedSqlCause() {
        var failure = new DataIntegrityViolationException("flush failed",
                new IllegalStateException(new SQLException("detail", "22001")));
        var response = handler.handleIntegrityViolation(failure);
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isEqualTo(Map.of("error", "A value exceeds the maximum length"));
    }
}
