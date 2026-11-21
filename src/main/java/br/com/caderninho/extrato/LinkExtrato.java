package br.com.caderninho.extrato;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Monta o endereço completo do extrato (ex.: https://caderninho.app/e/abc...), a partir da requisição atual. */
public final class LinkExtrato {

    private LinkExtrato() {
    }

    public static String absoluto(String token) {
        // Em produção, server.forward-headers-strategy=framework faz isto usar https e o domínio público.
        return ServletUriComponentsBuilder.fromCurrentContextPath().path("/e/{token}").buildAndExpand(token).toUriString();
    }
}
