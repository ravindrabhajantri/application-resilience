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
@Profile("resilience")
public class ServiceAResilienceController {

    private static final Logger logger = LoggerFactory.getLogger(ServiceAResilienceController.class);

    // Service A's own default response when Service B is completely unavailable
    private static final String DEFAULT_RESPONSE =
            "Default data from Service A (Service B is currently unavailable)";

    @Autowired
    private RestTemplate restTemplate;

    @GetMapping("/")
    @Bulkhead(name = "serviceB", fallbackMethod = "fallback")
    @CircuitBreaker(name = "serviceB", fallbackMethod = "fallback")
    @Retry(name = "serviceB", fallbackMethod = "fallback")
    public ResponseEntity<String> callServiceB() {
        logger.info("Attempting to call Service B");
        String response = restTemplate.getForObject(
                "http://resilience-service-b:8081/",
                String.class
        );
        logger.info("Response from Service B: {}", response);
        return ResponseEntity.ok(response);
    }

    public ResponseEntity<String> fallback(Throwable t) {

        if (t instanceof CallNotPermittedException) {
            // Service B circuit is open at A's level
            // This means B itself is overwhelmed (bulkhead 503 from B propagated here)
            // A owns this fallback — return default data to client
            logger.error("Fallback | reason=CircuitBreakerOpen | service=serviceB" +
                            " | action=returningDefaultData | message={}",
                    t.getMessage());
            return ResponseEntity.ok(
                    "[Service A - Degraded Mode] Service B circuit is open. " + DEFAULT_RESPONSE
            );
        }

        if (t instanceof BulkheadFullException) {
            // Service A itself is overwhelmed
            // Return 503 to client — A cannot serve even a default response
            logger.error("Fallback | reason=BulkheadFull | service=serviceA" +
                            " | action=propagating503 | message={}",
                    t.getMessage());
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("[Service A - Overloaded] Service A bulkhead is full. Please retry.");
        }

        if (t instanceof ResourceAccessException) {
            // Service B timed out at network level
            // A owns this — return default data to client
            logger.error("Fallback | reason=Timeout | service=serviceB" +
                            " | action=returningDefaultData | message={}",
                    t.getMessage());
            return ResponseEntity.ok(
                    "[Service A - Degraded Mode] Service B timed out. " + DEFAULT_RESPONSE
            );
        }

        if (t instanceof HttpServerErrorException ex) {
            int status = ex.getStatusCode().value();

            if (status == 503) {
                // Service B returned 503 — B itself is overloaded (bulkhead full)
                // B could not return default data — A must handle it
                // Return default data to client — A owns this recovery
                logger.error("Fallback | reason=ServiceBOverloaded | service=serviceB" +
                                " | status=503 | action=returningDefaultData | message={}",
                        ex.getMessage());
                return ResponseEntity.ok(
                        "[Service A - Degraded Mode] Service B is overloaded. " + DEFAULT_RESPONSE
                );
            }

            // Other 5xx errors from Service B
            logger.error("Fallback | reason=DownstreamError | service=serviceB" +
                            " | status={} | action=returningDefaultData | message={}",
                    ex.getStatusCode(),
                    ex.getMessage());
            return ResponseEntity.ok(
                    "[Service A - Degraded Mode] Service B returned error. " + DEFAULT_RESPONSE
            );
        }

        // Unknown error — A cannot recover, return 503 to client
        logger.error("Fallback | reason=UnexpectedError | service=serviceB" +
                        " | action=propagating503 | cause={} | message={}",
                t.getClass().getSimpleName(),
                t.getMessage());
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body("[Service A - Error] Unexpected error. Please retry.");
    }
}
/*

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
@Profile("resilience")
public class ServiceAResilienceController {

    private static final Logger logger = LoggerFactory.getLogger(ServiceAResilienceController.class);

    @Autowired
    private RestTemplate restTemplate;

    @GetMapping("/")
    @CircuitBreaker(name = "serviceB", fallbackMethod = "fallback")
    @Bulkhead(name = "serviceB", fallbackMethod = "fallback")
    @Retry(name = "serviceB", fallbackMethod = "fallback")
    public ResponseEntity<String> callServiceB() {
        logger.info("Attempting to call Service B");
       try{ String response = restTemplate.getForObject(
                "http://resilience-service-b:8081/",
                String.class
        );
        logger.info("Response from Service B: {}", response);
        return ResponseEntity.ok(response);
    } catch (Exception ex) {
           logger.error("Service-A ERROR while calling Service-B: {}", ex.getMessage());

        return ResponseEntity.status(500).body(
                "[Service-A] ERROR: Unable to process request at this time"
        );
    }
    }

    public ResponseEntity<String> fallback(Throwable t) {
                String fallbackResponse = "[Service-A] DEGRADED: Service-B unavailable. Returning default response.";

        logger.info("Service-A FALLBACK triggered: {}", t.getClass().getSimpleName());

        return ResponseEntity.ok(fallbackResponse);
    }

*/
/*    @GetMapping("/")
    @CircuitBreaker(name = "serviceB", fallbackMethod = "fallback")
    @Bulkhead(name = "serviceB", fallbackMethod = "fallback")
    @Retry(name = "serviceB", fallbackMethod = "fallback")
    public ResponseEntity<String> callServiceB() {
        logger.info("Attempting to call Service B");
        String response = restTemplate.getForObject(
                "http://resilience-service-b:8081/",
                String.class
        );
        logger.info("Response from Service B: {}", response);
        return ResponseEntity.ok(response);
    }

    public ResponseEntity<String> fallback(Throwable t) {
        logger.error("Fallback triggered | cause={} | message={}",
                t.getClass().getSimpleName(),
                t.getMessage()
        );
        if (t instanceof CallNotPermittedException) {
            logger.error("Circuit breaker OPEN for serviceB | state=OPEN");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body("Circuit breaker open. Service B temporarily unavailable.");
        }
        if (t instanceof BulkheadFullException) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Service B is too busy. Please try again later.");
        }
        if (t instanceof ResourceAccessException) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .body("Service B timeout. Please try again later.");
        }
        if (t instanceof HttpServerErrorException) {
            logger.error("ServiceB returned error | status={} | message={}",
                    ((HttpServerErrorException) t).getStatusCode(), t.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Service B returned server error.");
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Unexpected error calling Service B.");
    }*//*

}*/
