
package com.example.demo.controller;

import com.example.demo.entity.HealthCheck;
import com.example.demo.entity.DowntimePeriod;
import com.example.demo.repository.HealthCheckRepository;
import com.example.demo.repository.DowntimePeriodRepository;
import com.example.demo.repository.MonitoredAppRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/apps")
public class HealthCheckController {

    private final HealthCheckRepository checkRepository;
    private final DowntimePeriodRepository downtimeRepository;
    private final MonitoredAppRepository appRepository;

    public HealthCheckController(
            HealthCheckRepository checkRepository,
            DowntimePeriodRepository downtimeRepository,
            MonitoredAppRepository appRepository) {
        this.checkRepository = checkRepository;
        this.downtimeRepository = downtimeRepository;
        this.appRepository = appRepository;
    }

    @GetMapping("/{id}/history")
    public List<HealthCheck> getHistory(@PathVariable Long id) {
        checkAppExists(id);
        return checkRepository.findByAppIdOrderByCheckedAtDesc(id);
    }

    @GetMapping("/{id}/statistics")
    public Map<String, Object> getStatistics(@PathVariable Long id) {
        checkAppExists(id);

        List<HealthCheck> checks =
                checkRepository.findByAppIdOrderByCheckedAtDesc(id);

        long total = checks.size();

        long up = checks.stream()
                .filter(c -> "UP".equals(c.getStatus()))
                .count();

        long down = total - up;

        double successRate = total == 0
                ? 0
                : (double) up / total * 100;

        double averageResponseTime = checks.stream()
                .filter(c -> c.getResponseTimeMs() != null)
                .mapToLong(HealthCheck::getResponseTimeMs)
                .average()
                .orElse(0);

        LocalDateTime now = LocalDateTime.now();

        long totalSeconds = 0;
        long downtimeSeconds = 0;

        if (!checks.isEmpty()) {
            LocalDateTime monitoringStart = checks.stream()
                    .map(HealthCheck::getCheckedAt)
                    .min(LocalDateTime::compareTo)
                    .orElse(now);

            totalSeconds = Math.max(
                    0,
                    Duration.between(monitoringStart, now).getSeconds()
            );

            List<DowntimePeriod> periods =
                    downtimeRepository.findByAppIdOrderByStartedAtDesc(id);

            for (DowntimePeriod period : periods) {

                LocalDateTime start = period.getStartedAt().isBefore(monitoringStart)
                        ? monitoringStart
                        : period.getStartedAt();

                LocalDateTime end = period.getEndedAt() == null
                        || period.getEndedAt().isAfter(now)
                        ? now
                        : period.getEndedAt();

                if (end.isAfter(start)) {
                    downtimeSeconds += Duration.between(start, end).getSeconds();
                }
            }
        }

        downtimeSeconds = Math.min(downtimeSeconds, totalSeconds);

        long uptimeSeconds = totalSeconds - downtimeSeconds;

        double uptimePercent = totalSeconds == 0
                ? 0
                : (double) uptimeSeconds / totalSeconds * 100;

        return Map.of(
                "totalChecks", total,
                "successfulChecks", up,
                "failedChecks", down,
                "checkSuccessRatePercent",
                Math.round(successRate * 100.0) / 100.0,
                "uptimeSeconds", uptimeSeconds,
                "downtimeSeconds", downtimeSeconds,
                "availabilityPercent",
                Math.round(uptimePercent * 100.0) / 100.0,
                "averageResponseTimeMs",
                Math.round(averageResponseTime * 100.0) / 100.0
        );
    }

    private void checkAppExists(Long id) {
        if (!appRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Application not found"
            );
        }
    }
}
