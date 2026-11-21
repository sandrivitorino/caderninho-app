package br.com.caderninho.lancamento;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {

    List<Pagamento> findByClienteIdAndExcluidoEmIsNull(Long clienteId);

    List<Pagamento> findByExcluidoEmIsNull();

    boolean existsByChaveEnvio(String chaveEnvio);

    Optional<Pagamento> findByChaveEnvio(String chaveEnvio);
}
