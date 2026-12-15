
package com.duoc.tickets_s3.repository;

import com.duoc.tickets_s3.model.Evento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EventoRepository extends JpaRepository<Evento, Long> {

    Optional<Evento> findByNombre(String nombre);
}
