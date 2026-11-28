package com.daka.repo;

import com.daka.domain.DakaItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DakaItemRepository extends JpaRepository<DakaItem, Long> {
    List<DakaItem> findByOwnerOpenidAndEnabledTrueOrderByIdAsc(String ownerOpenid);

    List<DakaItem> findByOwnerOpenidOrderByIdAsc(String ownerOpenid);

    Optional<DakaItem> findByIdAndOwnerOpenid(Long id, String ownerOpenid);
}
