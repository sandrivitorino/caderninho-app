package br.com.caderninho.notificacao;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InscricaoPushRepository extends JpaRepository<InscricaoPush, Long> {

    Optional<InscricaoPush> findByEndpoint(String endpoint);
}
