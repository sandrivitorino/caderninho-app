package br.com.caderninho.cliente;

import br.com.caderninho.cobranca.TelefoneWhatsApp;
import br.com.caderninho.comum.Texto;
import br.com.caderninho.extrato.TokenExtrato;
import br.com.caderninho.historico.HistoricoService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras de cadastro de clientes. Toda mudança fica registrada no histórico. */
@Service
@Transactional
public class ClienteService {

    private static final String ENTIDADE = "Cliente";

    private final ClienteRepository repositorio;
    private final HistoricoService historico;
    private final Clock relogio;

    public ClienteService(ClienteRepository repositorio, HistoricoService historico, Clock relogio) {
        this.repositorio = repositorio;
        this.historico = historico;
        this.relogio = relogio;
    }

    public Cliente criar(String nome, String telefone, String observacao) {
        Cliente cliente = repositorio.save(new Cliente(nomeObrigatorio(nome), whatsApp(telefone), opcional(observacao)));
        historico.registrar(ENTIDADE, cliente.getId(), HistoricoService.CRIOU, null, cliente.retrato());
        return cliente;
    }

    public Cliente editar(Long id, String nome, String telefone, String observacao) {
        String nomeOk = nomeObrigatorio(nome);
        String telefoneOk = whatsApp(telefone);
        Cliente cliente = obter(id);
        Map<String, Object> antes = cliente.retrato();
        cliente.setNome(nomeOk);
        cliente.setTelefone(telefoneOk);
        cliente.setObservacao(opcional(observacao));
        repositorio.saveAndFlush(cliente); // flush roda o @PreUpdate e atualiza o nome de busca
        historico.registrar(ENTIDADE, id, HistoricoService.EDITOU, antes, cliente.retrato());
        return cliente;
    }

    public void excluir(Long id) {
        Cliente cliente = obter(id);
        cliente.setExcluidoEm(relogio.instant());
        historico.registrar(ENTIDADE, id, HistoricoService.EXCLUIU, cliente.retrato(), null);
    }

    public void restaurar(Long id) {
        Cliente cliente = obter(id);
        cliente.setExcluidoEm(null);
        historico.registrar(ENTIDADE, id, HistoricoService.RESTAUROU, null, cliente.retrato());
    }

    /** Troca o código do link de extrato: o link antigo para de funcionar. */
    public Cliente novoLinkExtrato(Long id) {
        Cliente cliente = obter(id);
        cliente.setTokenExtrato(TokenExtrato.novo());
        return cliente;
    }

    /** Guarda quando ela tocou em "Cobrar", para não cobrar a mesma pessoa duas vezes no dia. */
    public void marcarCobrado(Long id) {
        obter(id).setCobradoEm(relogio.instant());
    }

    /** "Já cobrei → Vai pagar outro dia": marca a cobrança de hoje e guarda o dia combinado (com histórico). */
    public void registrarCombinado(Long id, LocalDate data) {
        Cliente cliente = obter(id);
        Map<String, Object> antes = cliente.retrato();
        cliente.setCobradoEm(relogio.instant());
        cliente.setCombinadoPara(data);
        historico.registrar(ENTIDADE, id, HistoricoService.EDITOU, antes, cliente.retrato());
    }

    /** Busca por parte do nome, sem diferenciar acento nem maiúscula. Termo vazio lista todos. */
    @Transactional(readOnly = true)
    public List<Cliente> buscar(String termo) {
        String normalizado = Texto.normalizar(termo);
        if (normalizado.isEmpty()) {
            return repositorio.findByExcluidoEmIsNullOrderByNomeAsc();
        }
        return repositorio.findByNomeBuscaContainingAndExcluidoEmIsNull(normalizado).stream()
                .sorted(Comparator.comparing(Cliente::getNomeBusca))
                .toList();
    }

    @Transactional(readOnly = true)
    public Cliente obter(Long id) {
        return repositorio.findById(id).orElseThrow(() -> new NoSuchElementException("Cliente não encontrado: " + id));
    }

    private static String nomeObrigatorio(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Informe o nome do cliente");
        }
        return nome.trim().replaceAll("\\s+", " ");
    }

    /** Telefone é opcional; se vier, tem que ser um celular de WhatsApp válido, e é gravado formatado. */
    private static String whatsApp(String telefone) {
        if (telefone == null || telefone.isBlank()) {
            return null;
        }
        return TelefoneWhatsApp.formatar(telefone)
                .orElseThrow(() -> new IllegalArgumentException("WhatsApp inválido: use (DDD) 9XXXX-XXXX"));
    }

    private static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
