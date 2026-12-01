package br.com.caderninho.cliente;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    List<Cliente> findByExcluidoEmIsNullOrderByNomeAsc();

    List<Cliente> findByNomeBuscaContainingAndExcluidoEmIsNull(String termo);

    Optional<Cliente> findByTokenExtrato(String token);
}
