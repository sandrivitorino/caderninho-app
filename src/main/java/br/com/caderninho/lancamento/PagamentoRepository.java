package br.com.caderninho.lancamento;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {

    List<Pagamento> findByClienteIdAndExcluidoEmIsNull(Long clienteId);

    List<Pagamento> findByExcluidoEmIsNull();

    List<Pagamento> findByDataBetweenAndExcluidoEmIsNull(LocalDate inicio, LocalDate fim);

    boolean existsByChaveEnvio(String chaveEnvio);

    Optional<Pagamento> findByChaveEnvio(String chaveEnvio);
}
