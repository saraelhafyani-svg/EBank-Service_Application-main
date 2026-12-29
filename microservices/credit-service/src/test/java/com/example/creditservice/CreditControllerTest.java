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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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
    void shouldKeepTheCreditWhenKafkaIsDown() throws Exception {
        when(repository.save(any(CreditRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.writeValueAsString(any())).thenReturn("{}");
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenThrow(new org.springframework.kafka.KafkaException("broker down"));

        CreditRequest result = controller.submit(
                "client-1",
                new CreditController.NewCredit(new BigDecimal("10000"), 24)
        );

        assertEquals("PENDING", result.getStatus());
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

    @Test
    void shouldAcceptCreditRequest() throws Exception {
        CreditRequest credit = createCredit("CR-001", "PENDING");

        when(repository.findById("CR-001")).thenReturn(Optional.of(credit));
        when(repository.save(any(CreditRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.writeValueAsString(any()))
                .thenReturn("{\"type\":\"ACCEPTED\"}");

        CreditRequest result = controller.decide(
                "CR-001",
                new CreditController.Decision(true, "Dossier accepté")
        );

        assertEquals("ACCEPTED", result.getStatus());
        assertEquals("Dossier accepté", result.getReason());
        assertNotNull(result.getDecidedAt());

        verify(repository).save(credit);
        verify(kafka).send(eq("credit-events"), eq("CR-001"), anyString());
    }

    @Test
    void shouldRejectCreditRequest() throws Exception {
        CreditRequest credit = createCredit("CR-002", "PENDING");

        when(repository.findById("CR-002")).thenReturn(Optional.of(credit));
        when(repository.save(any(CreditRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.writeValueAsString(any()))
                .thenReturn("{\"type\":\"REJECTED\"}");

        CreditRequest result = controller.decide(
                "CR-002",
                new CreditController.Decision(false, "Revenus insuffisants")
        );

        assertEquals("REJECTED", result.getStatus());
        assertEquals("Revenus insuffisants", result.getReason());
        assertNotNull(result.getDecidedAt());

        verify(repository).save(credit);
        verify(kafka).send(eq("credit-events"), eq("CR-002"), anyString());
    }

    @Test
    void shouldRejectDecisionWithoutReason() {
        CreditRequest credit = createCredit("CR-003", "PENDING");

        when(repository.findById("CR-003")).thenReturn(Optional.of(credit));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.decide(
                        "CR-003",
                        new CreditController.Decision(true, " ")
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(repository, never()).save(any());
        verifyNoInteractions(kafka, mapper);
    }

    @Test
    void shouldRejectAlreadyProcessedCredit() {
        CreditRequest credit = createCredit("CR-004", "ACCEPTED");

        when(repository.findById("CR-004")).thenReturn(Optional.of(credit));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.decide(
                        "CR-004",
                        new CreditController.Decision(false, "Refus")
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(repository, never()).save(any());
        verifyNoInteractions(kafka, mapper);
    }

    @Test
    void shouldCalculateCreditStatistics() {
        Instant now = Instant.now();

        CreditRequest pending = createCredit("CR-005", "PENDING");
        pending.setCreatedAt(now);

        CreditRequest accepted = createCredit("CR-006", "ACCEPTED");
        accepted.setCreatedAt(now.minusSeconds(30));
        accepted.setDecidedAt(now.minusSeconds(20));

        CreditRequest rejected = createCredit("CR-007", "REJECTED");
        rejected.setCreatedAt(now.minusSeconds(60));
        rejected.setDecidedAt(now.minusSeconds(40));

        when(repository.findByCreatedAtBetween(any(Instant.class), any(Instant.class)))
                .thenReturn(List.of(pending, accepted, rejected));

        CreditController.Stats stats = controller.stats(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
        );

        assertEquals(1, stats.pending());
        assertEquals(1, stats.accepted());
        assertEquals(1, stats.rejected());
        assertEquals(15.0, stats.averageDecisionSeconds(), 0.001);

        verify(repository).findByCreatedAtBetween(
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    void shouldRejectReversedStatisticsPeriod() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.stats(LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(repository);
    }

    private CreditRequest createCredit(String reference, String status) {
        CreditRequest credit = new CreditRequest();
        credit.setReference(reference);
        credit.setClientId("client-1");
        credit.setAmount(new BigDecimal("10000"));
        credit.setMonths(24);
        credit.setStatus(status);
        credit.setCreatedAt(Instant.now());
        return credit;
    }
}
