package com.example.demo.controller;

import com.example.demo.repository.DowntimePeriodRepository;
import com.example.demo.repository.MonitoredAppRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/apps")
public class DowntimePeriodController {

    private final DowntimePeriodRepository downtimeRepository;
    private final MonitoredAppRepository appRepository;

    public DowntimePeriodController(
            DowntimePeriodRepository downtimeRepository,
            MonitoredAppRepository appRepository) {
        this.downtimeRepository = downtimeRepository;
        this.appRepository = appRepository;
    }

    public record DowntimeResponse(
            Long id,
            LocalDateTime startedAt,
            LocalDateTime endedAt,
            long durationSeconds
    ) {}

    @GetMapping("/{id}/downtime")
    public List<DowntimeResponse> getDowntime(@PathVariable Long id) {
        if (!appRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Application not found"
            );
        }

        return downtimeRepository
                .findByAppIdOrderByStartedAtDesc(id)
                .stream()
                .map(period -> {
                    LocalDateTime end = period.getEndedAt() == null
                            ? LocalDateTime.now()
                            : period.getEndedAt();

                    long duration = Duration.between(
                            period.getStartedAt(), end
                    ).getSeconds();

                    return new DowntimeResponse(
                            period.getId(),
                            period.getStartedAt(),
                            period.getEndedAt(),
                            duration
                    );
                })
                .toList();
    }
}