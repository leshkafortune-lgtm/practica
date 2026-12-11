
package com.example.demo;

import com.example.demo.entity.DowntimePeriod;
import com.example.demo.entity.HealthCheck;
import com.example.demo.entity.MonitoredApp;
import com.example.demo.repository.DowntimePeriodRepository;
import com.example.demo.repository.HealthCheckRepository;
import com.example.demo.repository.MonitoredAppRepository;
import com.example.demo.service.MonitoringService;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

class MonitoringServiceTests {

    private MonitoredAppRepository appRepository;
    private HealthCheckRepository checkRepository;
    private DowntimePeriodRepository downtimeRepository;
    private MonitoringService monitoringService;

    private HttpServer server;
    private AtomicInteger responseCode;
    private AtomicReference<String> responseBody;

    @BeforeEach
    void setUp() throws Exception {

        appRepository = mock(MonitoredAppRepository.class);
        checkRepository = mock(HealthCheckRepository.class);
        downtimeRepository = mock(DowntimePeriodRepository.class);

        monitoringService = new MonitoringService(
                appRepository,
                checkRepository,
                downtimeRepository
        );

        responseCode = new AtomicInteger(200);
        responseBody = new AtomicReference<>(
                "{\"status\":\"UP\"}"
        );

        server = HttpServer.create(
                new InetSocketAddress("localhost", 0), 0
        );

        server.createContext("/actuator/health", exchange -> {
            byte[] body = responseBody.get()
                    .getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json"
            );

            exchange.sendResponseHeaders(
                    responseCode.get(), body.length
            );

            exchange.getResponseBody().write(body);
            exchange.close();
        });

        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private MonitoredApp createApp() {
        MonitoredApp app = new MonitoredApp();
        app.setName("Test-App");
        app.setUrl(
                "http://localhost:" + server.getAddress().getPort()
        );
        app.setActive(true);
        return app;
    }

    @Test
    void successfulHealthCheck() {

        MonitoredApp app = createApp();

        when(downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        app.getId()
                )).thenReturn(Optional.empty());

        monitoringService.checkApp(app);

        verify(checkRepository).save(
                argThat(check ->
                        "UP".equals(check.getStatus())
                                && check.getHttpStatus() == 200
                )
        );
    }

    @Test
    void failedHealthCheck() {

        MonitoredApp app = createApp();

        responseBody.set("{\"status\":\"DOWN\"}");

        when(downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        app.getId()
                )).thenReturn(Optional.empty());

        monitoringService.checkApp(app);

        verify(checkRepository).save(
                argThat(check ->
                        "DOWN".equals(check.getStatus())
                                && check.getErrorMessage() != null
                )
        );

        verify(downtimeRepository).save(
                any(DowntimePeriod.class)
        );
    }

    @Test
    void invalidHealthResponse() {

        MonitoredApp app = createApp();

        responseBody.set("{\"message\":\"invalid\"}");

        when(downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        app.getId()
                )).thenReturn(Optional.empty());

        monitoringService.checkApp(app);

        verify(checkRepository).save(
                argThat(check ->
                        "DOWN".equals(check.getStatus())
                                && check.getErrorMessage()
                                .contains("Invalid health response")
                )
        );
    }

    @Test
    void httpError() {

        MonitoredApp app = createApp();

        responseCode.set(503);

        when(downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        app.getId()
                )).thenReturn(Optional.empty());

        monitoringService.checkApp(app);

        verify(checkRepository).save(
                argThat(check ->
                        "DOWN".equals(check.getStatus())
                                && check.getHttpStatus() == 503
                )
        );
    }

    @Test
    void downtimeEndsAfterRecovery() {

        MonitoredApp app = createApp();

        DowntimePeriod period = new DowntimePeriod();
        period.setApp(app);

        when(downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        app.getId()
                )).thenReturn(Optional.of(period));

        monitoringService.checkApp(app);

        assertNotNull(period.getEndedAt());

        verify(downtimeRepository).save(period);
    }

    @Test
    void checkAllAppsOnlyChecksActiveApplications() {

        MonitoredApp activeApp = createApp();

        MonitoredApp inactiveApp = createApp();
        inactiveApp.setActive(false);

        when(appRepository.findAll())
                .thenReturn(List.of(activeApp, inactiveApp));

        when(downtimeRepository
                .findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(
                        activeApp.getId()
                )).thenReturn(Optional.empty());

        monitoringService.checkAllApps();

        verify(checkRepository, times(1))
                .save(any(HealthCheck.class));
    }
}
