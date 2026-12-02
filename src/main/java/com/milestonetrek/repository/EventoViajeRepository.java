package com.milestonetrek.repository;

import com.milestonetrek.model.EventoViaje;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * Historial inmodificable: este repositorio solo permite agregar y consultar.
 * Extiende {@link Repository} (no JpaRepository) a propósito, para que no existan delete ni update.
 */
public interface EventoViajeRepository extends Repository<EventoViaje, Long> {
    <S extends EventoViaje> S save(S evento);
    List<EventoViaje> findByViajeIdOrderBySecuenciaAsc(Long viajeId);
    /** Todos los eventos, agrupables por viaje: sirve para analizar muchos viajes con una sola consulta. */
    List<EventoViaje> findAllByOrderByViajeIdAscSecuenciaAsc();
}
