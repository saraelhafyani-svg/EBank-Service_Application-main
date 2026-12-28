package com.example.creditservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/credits")
public class CreditController {
    record NewCredit(BigDecimal amount, int months) {}
    record Decision(boolean accepted, String reason) {}
    record Event(String eventId, String type, String reference, String clientId) {}
    record Stats(long pending, long accepted, long rejected, double averageDecisionSeconds) {}

    private static final Logger log = LoggerFactory.getLogger(CreditController.class);

    private final CreditRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper mapper;

    public CreditController(CreditRepository repository, KafkaTemplate<String, String> kafka, JsonMapper mapper) {
        this.repository = repository;
        this.kafka = kafka;
        this.mapper = mapper;
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public CreditRequest create(@RequestBody NewCredit body, @AuthenticationPrincipal Jwt jwt) {
        return submit(jwt.getSubject(), body);
    }

    // Shared by the Angular API and the MCP tool: same validation for both channels
    CreditRequest submit(String clientId, NewCredit body) {
        if (body.amount() == null || body.amount().signum() <= 0 || body.months() <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid amount or duration");
        var credit = new CreditRequest();
        credit.setReference("CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        credit.setClientId(clientId);
        credit.setAmount(body.amount());
        credit.setMonths(body.months());
        credit.setStatus("PENDING");
        credit.setCreatedAt(Instant.now());
        return publish(repository.save(credit), "CREATED");
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequest> mine(@AuthenticationPrincipal Jwt jwt) {
        return repository.findByClientIdOrderByCreatedAtDesc(jwt.getSubject());
    }

    @GetMapping("/{reference}")
    public CreditRequest one(@PathVariable String reference, @AuthenticationPrincipal Jwt jwt,
                             org.springframework.security.core.Authentication auth) {
        var credit = find(reference);
        boolean advisor = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADVISOR"));
        if (!advisor && !credit.getClientId().equals(jwt.getSubject()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return credit;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADVISOR')")
    public List<CreditRequest> all() { return repository.findAllByOrderByCreatedAtDesc(); }

    @PutMapping("/{reference}/decision")
    @PreAuthorize("hasRole('ADVISOR')")
    public CreditRequest decide(@PathVariable String reference, @RequestBody Decision body) {
        var credit = find(reference);
        if (!credit.getStatus().equals("PENDING"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already processed");
        if (body.reason() == null || body.reason().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reason required");
        credit.setStatus(body.accepted() ? "ACCEPTED" : "REJECTED");
        credit.setReason(body.reason());
        credit.setDecidedAt(Instant.now());
        return publish(repository.save(credit), credit.getStatus());
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADVISOR')")
    public Stats stats(@RequestParam(defaultValue = "2000-01-01") LocalDate from,
                       @RequestParam(defaultValue = "2100-01-01") LocalDate to) {
        if (from.isAfter(to))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must not be after 'to'");
        var zone = ZoneId.systemDefault();
        var list = repository.findByCreatedAtBetween(from.atStartOfDay(zone).toInstant(),
                to.plusDays(1).atStartOfDay(zone).toInstant());
        double average = list.stream().filter(c -> c.getDecidedAt() != null)
                .mapToLong(c -> Duration.between(c.getCreatedAt(), c.getDecidedAt()).toSeconds())
                .average().orElse(0);
        return new Stats(count(list, "PENDING"), count(list, "ACCEPTED"), count(list, "REJECTED"), average);
    }

    private long count(List<CreditRequest> list, String status) {
        return list.stream().filter(c -> c.getStatus().equals(status)).count();
    }

    private CreditRequest find(String reference) {
        return repository.findById(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private CreditRequest publish(CreditRequest c, String type) {
        var event = new Event(UUID.randomUUID().toString(), type, c.getReference(), c.getClientId());
        try {
            kafka.send(KafkaConfig.TOPIC, c.getReference(), mapper.writeValueAsString(event));
        } catch (KafkaException e) {
            // The credit is already saved: an unavailable broker only costs the notification
            log.error("Event {} for credit {} was not published", type, c.getReference(), e);
        }
        return c;
    }
}
