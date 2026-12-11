
package com.example.demo.repository;

import com.example.demo.entity.HealthCheck;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HealthCheckRepository extends JpaRepository<HealthCheck, Long> {

    List<HealthCheck> findByAppIdOrderByCheckedAtDesc(Long appId);

    @Modifying
    @Query("DELETE FROM HealthCheck h WHERE h.app.id = :appId")
    void deleteAllByAppId(@Param("appId") Long appId);
}
