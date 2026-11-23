package br.com.caderninho.comum;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Dados que todas as telas recebem. */
@ControllerAdvice
public class AtributosGlobais {

    /** O endereço da página atual, para o layout destacar a aba certa (Hoje, Clientes, Ajustes). */
    @ModelAttribute("caminhoAtual")
    public String caminhoAtual(HttpServletRequest requisicao) {
        return requisicao.getRequestURI();
    }
}
