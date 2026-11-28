package com.daka.repo;

import com.daka.domain.DailyReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyReportRepository extends JpaRepository<DailyReport, Long> {

    Optional<DailyReport> findByCheckerOpenidAndReportDate(String checkerOpenid, LocalDate reportDate);

    List<DailyReport> findBySupervisorOpenidOrderByReportDateDesc(String supervisorOpenid);

    List<DailyReport> findByCheckerOpenidOrderByReportDateDesc(String checkerOpenid);
}
