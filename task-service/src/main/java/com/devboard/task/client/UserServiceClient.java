package com.devboard.task.client;

import com.devboard.task.dto.UserResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

/**
 * HTTP client for calling user-service via Eureka service discovery.
 * Uses @LoadBalanced RestTemplate for client-side load balancing.
 * Wrapped in a Circuit Breaker to handle user-service unavailability gracefully.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceClient {

    private final RestTemplate restTemplate;
    private final CircuitBreakerFactory<?, ?> circuitBreakerFactory;

    private static final String USER_SERVICE_URL = "http://user-service/api/users/{id}";

    /**
     * Fetches a user by ID from user-service.
     * If user-service is unavailable or circuit is open, returns empty (graceful degradation).
     *
     * @param userId    the user ID to look up
     * @param authToken the Bearer token to forward (service-to-service auth)
     */
    public Optional<UserResponse> getUserById(Long userId, String authToken) {
        CircuitBreaker circuitBreaker = circuitBreakerFactory.create("userService");

        return circuitBreaker.run(
                () -> {
                    log.debug("Calling user-service for userId: {}", userId);
                    try {
                        ResponseEntity<UserResponse> response = restTemplate.getForEntity(
                                USER_SERVICE_URL, UserResponse.class, userId);
                        return Optional.ofNullable(response.getBody());
                    } catch (HttpClientErrorException.NotFound e) {
                        log.warn("User {} not found in user-service", userId);
                        return Optional.empty();
                    }
                },
                throwable -> {
                    log.warn("Circuit breaker fallback: user-service unavailable. Error: {}",
                            throwable.getMessage());
                    return Optional.empty();
                }
        );
    }

    /**
     * Validates that a user exists. Returns true if found, false if not found or service down.
     */
    public boolean userExists(Long userId, String authToken) {
        return getUserById(userId, authToken).isPresent();
    }
}
