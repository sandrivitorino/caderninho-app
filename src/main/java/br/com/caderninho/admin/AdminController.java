package br.com.caderninho.admin;

import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.historico.HistoricoRepository;
import br.com.caderninho.lancamento.LancamentoService;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Área do administrador (só role ADMIN, regra no SegurancaConfig):
 * ver o histórico de alterações e restaurar o que foi excluído por engano.
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final HistoricoRepository historico;
    private final LancamentoService lancamentos;
    private final ClienteService clientes;

    public AdminController(HistoricoRepository historico, LancamentoService lancamentos, ClienteService clientes) {
        this.historico = historico;
        this.lancamentos = lancamentos;
        this.clientes = clientes;
    }

    @GetMapping("/historico")
    public String historico(Model model) {
        model.addAttribute("linhas", historico.findTop200ByOrderByQuandoDescIdDesc());
        return "admin/historico";
    }

    @PostMapping("/restaurar/{entidade}/{id}")
    public String restaurar(@PathVariable String entidade, @PathVariable Long id, RedirectAttributes redirect) {
        switch (entidade) {
            case "VendaFiado" -> lancamentos.restaurarVenda(id);
            case "Pagamento" -> lancamentos.restaurarPagamento(id);
            case "Cliente" -> clientes.restaurar(id);
            default -> throw new NoSuchElementException("Tipo desconhecido: " + entidade);
        }
        redirect.addFlashAttribute("aviso", entidade + " " + id + " restaurado.");
        return "redirect:/admin/historico";
    }
}
