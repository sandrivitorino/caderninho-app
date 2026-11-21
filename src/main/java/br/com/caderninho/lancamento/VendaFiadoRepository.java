package br.com.caderninho.lancamento;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VendaFiadoRepository extends JpaRepository<VendaFiado, Long> {

    List<VendaFiado> findByClienteIdAndExcluidoEmIsNull(Long clienteId);

    List<VendaFiado> findByExcluidoEmIsNull();

    boolean existsByChaveEnvio(String chaveEnvio);

    Optional<VendaFiado> findByChaveEnvio(String chaveEnvio);
}
