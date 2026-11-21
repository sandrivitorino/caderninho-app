package br.com.caderninho.historico;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoRepository extends JpaRepository<HistoricoAlteracao, Long> {
}
