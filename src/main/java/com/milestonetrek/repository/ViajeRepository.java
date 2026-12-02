package com.milestonetrek.repository;

import com.milestonetrek.model.Viaje;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ViajeRepository extends JpaRepository<Viaje, Long> {
    List<Viaje> findAllByOrderByIdDesc();
    List<Viaje> findByConductorIdOrderByIdDesc(Long conductorId);
    List<Viaje> findByClienteIdOrderByIdDesc(Long clienteId);
    Optional<Viaje> findByCodigoPublico(String codigoPublico);
    List<Viaje> findByCodigoPublicoIsNull();
    long countByEstadoNot(Viaje.Estado estado);
    long countByConductorIdAndEstadoNot(Long conductorId, Viaje.Estado estado);
}
