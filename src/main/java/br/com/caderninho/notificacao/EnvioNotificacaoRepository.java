package br.com.caderninho.notificacao;

import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnvioNotificacaoRepository extends JpaRepository<EnvioNotificacao, Long> {

    boolean existsByTipoAndData(String tipo, LocalDate data);
}
