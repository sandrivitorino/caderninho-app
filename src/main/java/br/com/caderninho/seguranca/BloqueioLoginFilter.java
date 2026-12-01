package br.com.caderninho.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Recusa o POST de /login de um endereço bloqueado, antes mesmo de conferir a senha. */
class BloqueioLoginFilter extends OncePerRequestFilter {

    private final TentativasLogin tentativas;

    BloqueioLoginFilter(TentativasLogin tentativas) {
        this.tentativas = tentativas;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI().substring(request.getContextPath().length());
        return !("POST".equals(request.getMethod()) && "/login".equals(caminho));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (tentativas.bloqueado(request.getRemoteAddr())) {
            response.sendRedirect(request.getContextPath() + "/login?bloqueado");
            return;
        }
        chain.doFilter(request, response);
    }
}
