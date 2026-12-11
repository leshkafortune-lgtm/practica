
package com.example.demo.controller;

import com.example.demo.entity.MonitoredApp;
import com.example.demo.repository.MonitoredAppRepository;
import com.example.demo.repository.HealthCheckRepository;
import com.example.demo.repository.DowntimePeriodRepository;
import com.example.demo.service.MonitoringService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/apps")
public class MonitoredAppController {

    private final MonitoredAppRepository repository;
    private final HealthCheckRepository checkRepository;
    private final DowntimePeriodRepository downtimeRepository;
    private final MonitoringService monitoringService;

    public MonitoredAppController(
            MonitoredAppRepository repository,
            HealthCheckRepository checkRepository,
            DowntimePeriodRepository downtimeRepository,
            MonitoringService monitoringService) {
        this.repository = repository;
        this.checkRepository = checkRepository;
        this.downtimeRepository = downtimeRepository;
        this.monitoringService = monitoringService;
    }

    public record AppRequest(
            @NotBlank String name,
            @NotBlank
            @Pattern(regexp = "^https?://.+",
                    message = "URL must start with http:// or https://")
            String url
    ) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MonitoredApp addApp(@Valid @RequestBody AppRequest request) {
        if (repository.existsByUrl(request.url())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Application with this URL already exists"
            );
        }

        MonitoredApp app = new MonitoredApp();
        app.setName(request.name());
        app.setUrl(request.url());
        return repository.save(app);
    }

    @GetMapping
    public List<MonitoredApp> getAllApps() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public MonitoredApp getApp(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Application not found"
                ));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteApp(@PathVariable Long id) {
        if (!repository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Application not found"
            );
        }

        checkRepository.deleteAllByAppId(id);
        downtimeRepository.deleteAllByAppId(id);
        repository.deleteById(id);
    }

    @PatchMapping("/{id}/active")
    public MonitoredApp setActive(
            @PathVariable Long id,
            @RequestParam boolean active) {
        MonitoredApp app = getApp(id);
        app.setActive(active);
        return repository.save(app);
    }

    @PostMapping("/{id}/check")
    public String checkNow(@PathVariable Long id) {
        MonitoredApp app = getApp(id);
        monitoringService.checkApp(app);
        return "Check completed";
    }
}
