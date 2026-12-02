package com.milestonetrek.repository;

import com.milestonetrek.model.Camion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CamionRepository extends JpaRepository<Camion, Long> {
    boolean existsByPlaca(String placa);
    List<Camion> findAllByOrderByCreadoEnDesc();
}
