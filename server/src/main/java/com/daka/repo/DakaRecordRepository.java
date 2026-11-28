package com.daka.repo;

import com.daka.domain.DakaRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface DakaRecordRepository extends JpaRepository<DakaRecord, Long> {

    List<DakaRecord> findByOwnerOpenidAndCheckDateOrderByIdAsc(String ownerOpenid, LocalDate checkDate);

    List<DakaRecord> findByOwnerOpenidAndCheckDateBetweenOrderByIdAsc(String ownerOpenid, LocalDate start, LocalDate end);

    List<DakaRecord> findByItemIdOrderByCheckDateAsc(Long itemId);

    boolean existsByItemIdAndCheckDateAndType(Long itemId, LocalDate checkDate, DakaRecord.RecordType type);
}
