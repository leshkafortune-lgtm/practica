
package com.example.demo.repository;

import com.example.demo.entity.MonitoredApp;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitoredAppRepository extends JpaRepository<MonitoredApp, Long> {

    boolean existsByUrl(String url);
}
