package com.example.ezfood.repository;

import com.example.ezfood.entity.Entrega;
import com.example.ezfood.entity.StatusEntrega;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface EntregaRepository extends JpaRepository<Entrega, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Entrega e where e.id = :id")
    Optional<Entrega> findByIdForUpdate(@Param("id") Long id);

    List<Entrega> findByMotoboyId(Long motoboyId);
    List<Entrega> findByRestauranteId(Long restauranteId);
    List<Entrega> findByStatus(StatusEntrega status);
    boolean existsByRestauranteId(Long restauranteId);
    boolean existsByMotoboyId(Long motoboyId);
    boolean existsByMotoboyIdAndStatusIn(Long motoboyId, List<StatusEntrega> status);
}
