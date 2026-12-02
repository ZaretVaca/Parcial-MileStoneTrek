package com.milestonetrek.repository;

import com.milestonetrek.model.Auditoria;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * HU-12: la auditoría solo se agrega y se consulta. Extiende {@link Repository} (no JpaRepository) a propósito,
 * para que no existan delete ni update. Fechas: desde (incluida) hasta (excluida).
 */
public interface AuditoriaRepository extends Repository<Auditoria, Long> {

    <S extends Auditoria> S save(S registro);

    @Query("select a from Auditoria a where lower(a.usuario) like lower(concat('%', :usuario, '%'))"
            + " and a.fechaHora >= :desde and a.fechaHora < :hasta order by a.id desc")
    List<Auditoria> filtrar(@Param("usuario") String usuario, @Param("desde") LocalDateTime desde,
                            @Param("hasta") LocalDateTime hasta, Pageable pagina);

    @Query("select a from Auditoria a where lower(a.usuario) like lower(concat('%', :usuario, '%'))"
            + " and a.accion = :accion and a.fechaHora >= :desde and a.fechaHora < :hasta order by a.id desc")
    List<Auditoria> filtrarPorAccion(@Param("usuario") String usuario, @Param("accion") Auditoria.Accion accion,
                                     @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                     Pageable pagina);
}
