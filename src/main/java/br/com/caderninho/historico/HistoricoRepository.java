package br.com.caderninho.historico;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoRepository extends JpaRepository<HistoricoAlteracao, Long> {

    /** As 200 alterações mais recentes. */
    List<HistoricoAlteracao> findTop200ByOrderByQuandoDescIdDesc();
}
