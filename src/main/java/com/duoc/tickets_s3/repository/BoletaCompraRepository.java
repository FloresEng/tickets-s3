package com.duoc.tickets_s3.repository;

import com.duoc.tickets_s3.model.BoletaCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BoletaCompraRepository extends JpaRepository<BoletaCompra, Long> {
}
