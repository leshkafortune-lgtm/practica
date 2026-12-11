
package com.example.demo.service;

import com.example.demo.entity.DowntimePeriod;
import com.example.demo.entity.HealthCheck;
import com.example.demo.entity.MonitoredApp;
import com.example.demo.repository.DowntimePeriodRepository;
import com.example.demo.repository.HealthCheckRepository;
import com.example.demo.repository.MonitoredAppRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class MonitoringService {

    private final MonitoredAppRepository appRepository;
    private final HealthCheckRepository checkRepository;
    private final DowntimePeriodRepository downtimeRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public MonitoringService(
            MonitoredAppRepository appRepository,
            HealthCheckRepository checkRepository,
            DowntimePeriodRepository downtimeRepository) {

        this.appRepository = appRepository;
        this.checkRepository = checkRepository;
        this.downtimeRepository = downtimeRepository;
    }

    @Scheduled(fixedDelayString = "${monitoring.interval-ms:60000}")
    public void checkAllApps() {

        appRepository.findAll().stream()
                .filter(MonitoredApp::isActive)
                .forEach(app -> {
                    try {
                        checkApp(app);
                    } catch (Exception e) {
                        System.err.println(
                                "Monitoring error for "
                                        + app.getName()
                                        + ": " + e.getMessage()
                        );
                    }
                });
    }

    @Transactional
    public void checkApp(MonitoredApp app) {

        HealthCheck check = new HealthCheck();
        check.setApp(app);

        long startTime = System.nanoTime();

        try {
            String baseUrl = app.getUrl().replaceAll("/+$", "");

            String healthUrl = baseUrl.endsWith("/actuator/health")
                    ? baseUrl
                    : baseUrl + "/actuator/health";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(healthUrl))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            long responseTime =
                    (System.nanoTime() - startTime) / 1_000_000;

            int statusCode = response.statusCode();

            check.setResponseTimeMs(responseTime);
            check.setHttpStatus(statusCode);

            if (statusCode < 200 || statusCode >= 300) {

                check.setStatus("DOWN");
                check.setErrorMessage("HTTP error: " + statusCode);

            } else {

                JsonNode json = objectMapper.readTree(response.body());

                JsonNode statusNode = json.get("status");

                if (statusNode == null || !statusNode.isTextual()) {

                    check.setStatus("DOWN");
                    check.setErrorMessage(
                            "Invalid health response: status field missing"
                    );

                } else {

                    String healthStatus = statusNode.asText();

                    if ("UP".equalsIgnoreCase(healthStatus)) {

                        check.setStatus("UP");

                    } else if ("DOWN".equalsIgnoreCase(healthStatus)) {

                        check.setStatus("DOWN");
                        check.setErrorMessage(
                                "Target service reported DOWN"
                        );

                    } else {

                        check.setStatus("DOWN");
                        check.setErrorMessage(
                                "Unexpected health status: " + healthStatus
                        );
                    }
                }
            }

        } catch (HttpTimeoutException e) {

            check.setStatus("DOWN");
            check.setErrorMessage("Timeout: " + e.getMessage());

        } catch (JsonProcessingException e) {

            check.setStatus("DOWN");
            check.setErrorMessage(
                    "Invalid health JSON: " + e.getOriginalMessage()
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
            check.setStatus("DOWN");
            check.setErrorMessage("Request interrupted");

        } catch (IOException e) {

            check.setStatus("DOWN");
            check.setErrorMessage(
                    "Connection error: " + e.getMessage()
            );

        } catch (Exception e) {

            check.setStatus("DOWN");
            check.setErrorMessage(
                    e.getMessage() == null
                            ? "Unknown monitoring error"
                            : e.getMessage()
            );
        }

        if (check.getResponseTimeMs() == null) {
            check.setResponseTimeMs(
                    (System.nanoTime() - startTime) / 1_000_000
            );
        }

        checkRepository.save(check);

        updateDowntime(app, check.getStatus());
    }

    private void updateDowntime(
            MonitoredApp app,
            String status) {

        var activeDowntime = downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        app.getId()
                );

        if ("DOWN".equals(status)) {

            if (activeDowntime.isEmpty()) {

                DowntimePeriod period = new DowntimePeriod();

                period.setApp(app);
                period.setStartedAt(LocalDateTime.now());

                downtimeRepository.save(period);
            }

        } else {

            activeDowntime.ifPresent(period -> {

                period.setEndedAt(LocalDateTime.now());

                downtimeRepository.save(period);
            });
        }
    }
}
