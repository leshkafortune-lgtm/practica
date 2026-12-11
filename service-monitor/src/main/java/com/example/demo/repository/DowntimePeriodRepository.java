
package com.example.demo.repository;

import com.example.demo.entity.DowntimePeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DowntimePeriodRepository extends JpaRepository<DowntimePeriod, Long> {

    List<DowntimePeriod> findByAppIdOrderByStartedAtDesc(Long appId);

    Optional<DowntimePeriod> findFirstByAppIdAndEndedAtIsNullOrderByStartedAtDesc(Long appId);

    @Modifying
    @Query("DELETE FROM DowntimePeriod d WHERE d.app.id = :appId")
    void deleteAllByAppId(@Param("appId") Long appId);
}
