package com.daka.repo;

import com.daka.domain.Binding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BindingRepository extends JpaRepository<Binding, Long> {

    Optional<Binding> findByCheckerOpenidAndSupervisorOpenid(String checkerOpenid, String supervisorOpenid);

    Optional<Binding> findFirstByCheckerOpenidAndStatus(String checkerOpenid, Binding.Status status);

    Optional<Binding> findFirstBySupervisorOpenidAndStatus(String supervisorOpenid, Binding.Status status);

    List<Binding> findBySupervisorOpenidAndStatus(String supervisorOpenid, Binding.Status status);

    List<Binding> findByCheckerOpenidOrSupervisorOpenid(String checkerOpenid, String supervisorOpenid);
}
