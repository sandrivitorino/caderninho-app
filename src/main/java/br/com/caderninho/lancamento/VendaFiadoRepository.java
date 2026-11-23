package br.com.caderninho.lancamento;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VendaFiadoRepository extends JpaRepository<VendaFiado, Long> {

    List<VendaFiado> findByClienteIdAndExcluidoEmIsNull(Long clienteId);

    List<VendaFiado> findByExcluidoEmIsNull();

    /** Vendas fiado de um período, sem as excluídas e sem a dívida trazida do caderno. */
    List<VendaFiado> findByDataCompraBetweenAndExcluidoEmIsNullAndDoCadernoFalse(LocalDate inicio, LocalDate fim);

    boolean existsByChaveEnvio(String chaveEnvio);

    Optional<VendaFiado> findByChaveEnvio(String chaveEnvio);
}
