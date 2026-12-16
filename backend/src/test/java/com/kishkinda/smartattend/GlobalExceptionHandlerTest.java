package com.kishkinda.smartattend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kishkinda.smartattend.exception.ApiError;
import com.kishkinda.smartattend.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.CannotCreateTransactionException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void transientDatabaseFailuresReturnServiceUnavailableWithoutSqlDetails() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/public/institution");

        ResponseEntity<ApiError> resourceFailure = handler.handleTransientDatabaseError(
                new DataAccessResourceFailureException("Communications link failure jdbc:mysql://secret-host:22969"),
                req);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resourceFailure.getStatusCode());
        assertNotNull(resourceFailure.getBody());
        assertEquals(503, resourceFailure.getBody().status());
        assertFalse(resourceFailure.getBody().message().contains("jdbc:mysql"));
        assertTrue(resourceFailure.getBody().message().contains("temporarily unavailable"));

        ResponseEntity<ApiError> txFailure = handler.handleTransientDatabaseError(
                new CannotCreateTransactionException("Could not open JPA EntityManager for transaction"),
                req);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, txFailure.getStatusCode());
        assertNotNull(txFailure.getBody());
        assertFalse(txFailure.getBody().message().contains("EntityManager"));
    }

    @Test
    void unexpectedServerErrorsDoNotLeakInternalExceptionMessages() {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/admin/dashboard");

        ResponseEntity<ApiError> response = handler.handleGeneric(
                new IllegalStateException("Internal null pointer with DB credential hint"),
                req);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(500, response.getBody().status());
        assertFalse(response.getBody().message().contains("Internal null pointer"));
        assertFalse(response.getBody().message().contains("credential"));
    }
}
