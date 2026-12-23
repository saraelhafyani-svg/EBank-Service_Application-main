package com.example.creditservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreditControllerTest {

    @Mock
    private CreditRepository repository;

    @Mock
    private KafkaTemplate<String, String> kafka;

    @Mock
    private JsonMapper mapper;

    @InjectMocks
    private CreditController controller;

    @Test
    void shouldCreateCreditRequest() throws Exception {
        when(repository.save(any(CreditRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(mapper.writeValueAsString(any()))
                .thenReturn("{\"type\":\"CREATED\"}");

        CreditRequest result = controller.submit(
                "client-1",
                new CreditController.NewCredit(new BigDecimal("10000"), 24)
        );

        assertNotNull(result);
        assertNotNull(result.getReference());
        assertEquals("client-1", result.getClientId());
        assertEquals(new BigDecimal("10000"), result.getAmount());
        assertEquals(24, result.getMonths());
        assertEquals("PENDING", result.getStatus());
        assertNotNull(result.getCreatedAt());

        verify(repository).save(any(CreditRequest.class));
        verify(kafka).send(eq("credit-events"), anyString(), anyString());
    }

    @Test
    void shouldRejectNullAmount() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.submit(
                        "client-1",
                        new CreditController.NewCredit(null, 12)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(repository, kafka, mapper);
    }

    @Test
    void shouldRejectZeroAmount() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.submit(
                        "client-1",
                        new CreditController.NewCredit(BigDecimal.ZERO, 12)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(repository, kafka, mapper);
    }

    @Test
    void shouldRejectNegativeAmount() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.submit(
                        "client-1",
                        new CreditController.NewCredit(new BigDecimal("-100"), 12)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(repository, kafka, mapper);
    }

    @Test
    void shouldRejectInvalidDuration() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.submit(
                        "client-1",
                        new CreditController.NewCredit(new BigDecimal("5000"), 0)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(repository, kafka, mapper);
    }

    @Test
    void shouldReturnNotFoundForUnknownCredit() {
        when(repository.findById("UNKNOWN"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.one("UNKNOWN", null, null)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
