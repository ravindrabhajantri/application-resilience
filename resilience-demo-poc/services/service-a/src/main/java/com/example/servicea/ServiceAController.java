package com.example.servicea;

import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.context.annotation.Profile;

@RestController
@Profile("!resilience")
public class ServiceAController {

    private static final Logger logger = LoggerFactory.getLogger(ServiceAController.class);

    @Autowired
    private RestTemplate restTemplate;

    @GetMapping("/")
    public ResponseEntity<String> callServiceB() {
        logger.info("Attempting to call Service B");
        try {
            String response = restTemplate.getForObject(
                    "http://resilience-service-b:8081/",
                    String.class
            );
            logger.info("Response from Service B: {}", response);
            return ResponseEntity.ok(response);

        } catch (HttpServerErrorException ex) {
            // ✅ Log without stack trace
            logger.error("ServiceB error | status={} | message={}",
                    ex.getStatusCode(),
                    ex.getMessage()
            );
            // Pass through actual status — intentional for demo scenarios
            // to show system degradation without R4j
            return ResponseEntity
                    .status(ex.getStatusCode())
                    .body("ServiceB error: " + ex.getMessage());

        } catch (ResourceAccessException ex) {
            // ✅ Log without stack trace
            logger.error("ServiceB timeout | message={}", ex.getMessage());
            return ResponseEntity
                    .status(HttpStatus.GATEWAY_TIMEOUT)
                    .body("ServiceB timeout: " + ex.getMessage());

        } catch (Exception ex) {
            // ✅ Log without stack trace
            logger.error("Unexpected error | cause={} | message={}",
                    ex.getClass().getSimpleName(),
                    ex.getMessage()
            );
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Unexpected error: " + ex.getMessage());
        }
    }
/*
    @GetMapping("/")
    public ResponseEntity<String> callServiceB() {
        logger.info("Attempting to call Service B");
        String response = restTemplate.getForObject(
                "http://resilience-service-b:8081/",
                String.class
        );
        logger.info("Response from Service B: {}", response);
        return ResponseEntity.ok(response);
    }
*/
}