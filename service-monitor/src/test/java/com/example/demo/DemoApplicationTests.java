
package com.example.demo;

import com.example.demo.controller.MonitoredAppController;
import com.example.demo.entity.MonitoredApp;
import com.example.demo.repository.DowntimePeriodRepository;
import com.example.demo.repository.HealthCheckRepository;
import com.example.demo.repository.MonitoredAppRepository;
import com.example.demo.service.MonitoringService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoApplicationTests {

    private MonitoredAppRepository repository;
    private HealthCheckRepository checkRepository;
    private DowntimePeriodRepository downtimeRepository;
    private MonitoringService monitoringService;
    private MonitoredAppController controller;

    @BeforeEach
    void setUp() {
        repository = mock(MonitoredAppRepository.class);
        checkRepository = mock(HealthCheckRepository.class);
        downtimeRepository = mock(DowntimePeriodRepository.class);
        monitoringService = mock(MonitoringService.class);

        controller = new MonitoredAppController(
                repository,
                checkRepository,
                downtimeRepository,
                monitoringService
        );
    }

    @Test
    void addAppSuccessfully() {
        when(repository.existsByUrl("https://google.com"))
                .thenReturn(false);

        when(repository.save(any(MonitoredApp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var request = new MonitoredAppController.AppRequest(
                "Google", "https://google.com"
        );

        MonitoredApp result = controller.addApp(request);

        assertEquals("Google", result.getName());
        assertEquals("https://google.com", result.getUrl());
    }

    @Test
    void addDuplicateApp() {
        when(repository.existsByUrl("https://google.com"))
                .thenReturn(true);

        var request = new MonitoredAppController.AppRequest(
                "Google", "https://google.com"
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.addApp(request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void getExistingApp() {
        MonitoredApp app = new MonitoredApp();
        app.setName("Google");

        when(repository.findById(1L))
                .thenReturn(Optional.of(app));

        assertSame(app, controller.getApp(1L));
    }

    @Test
    void getNonExistingApp() {
        when(repository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.getApp(999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void changeAppActivity() {
        MonitoredApp app = new MonitoredApp();
        app.setActive(true);

        when(repository.findById(1L))
                .thenReturn(Optional.of(app));

        when(repository.save(any(MonitoredApp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MonitoredApp result = controller.setActive(1L, false);

        assertFalse(result.isActive());
    }

    @Test
    void deleteExistingApp() {
        when(repository.existsById(1L)).thenReturn(true);

        assertDoesNotThrow(() -> controller.deleteApp(1L));

        verify(checkRepository).deleteAllByAppId(1L);
        verify(downtimeRepository).deleteAllByAppId(1L);
        verify(repository).deleteById(1L);
    }

    @Test
    void deleteNonExistingApp() {
        when(repository.existsById(999L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.deleteApp(999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(repository, never()).deleteById(999L);
        verify(checkRepository, never()).deleteAllByAppId(999L);
        verify(downtimeRepository, never()).deleteAllByAppId(999L);
    }
}
