# Caderninho

Sistema de controle de fiado para um açougue de bairro, feito para ser usado no celular.

O açougue controlava tudo num caderno de papel: quem comprou, quanto deve e quando combinou pagar. A parte mais difícil não era anotar, era **cobrar**: lembrar quem venceu, quem pagou só uma parte e mandar mensagem para cada cliente. O Caderninho substitui o caderno, faz as contas sozinho, avisa o que vence no dia e deixa a cobrança pelo WhatsApp a dois toques.

<p align="center">
  <img src="docs/imagens/hoje.png" alt="Tela Hoje: dinheiro na rua e clientes vencidos" width="200">
  <img src="docs/imagens/cliente.png" alt="Cliente com pagamento parcial e o que falta pagar" width="200">
  <img src="docs/imagens/clientes.png" alt="Lista de clientes com o saldo de cada um" width="200">
  <img src="docs/imagens/extrato.png" alt="Extrato do mês: vendido fiado e recebido" width="200">
</p>
<p align="center"><sub>Dados fictícios.</sub></p>

## Funcionalidades

- **Fiado e pagamentos**: vendas com data de cobrança, pagamentos parciais ou por item, e crédito quando o cliente paga a mais.
- **Tela "Hoje"**: dinheiro na rua, recebido no mês, quem está vencido (e há quantos dias) e quem combinou pagar depois.
- **Cobrança pelo WhatsApp**: abre a conversa do cliente com a mensagem pronta, listando os itens em aberto e a chave Pix. O envio é sempre manual: o sistema não manda nada sozinho.
- **Notificações push**: aviso ao longo do dia com os nomes de quem vence hoje.
- **Extrato do cliente**: link público, sem login e somente leitura, protegido por um token aleatório de 256 bits.
- **Extrato geral**: vendido e recebido por período, separado por forma de pagamento.
- **Nada se perde**: exclusão lógica e histórico de alterações (antes e depois), com restauração pelo administrador.
- **PWA**: instalável na tela inicial do Android, sem loja de aplicativos.

## Tecnologias

| | |
|---|---|
| Back-end | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Security, Validation) |
| Banco | PostgreSQL em produção, H2 em desenvolvimento e testes, migrações com Flyway |
| Front-end | Thymeleaf renderizado no servidor, CSS próprio *mobile-first* e JavaScript sem framework |
| Notificações | Web Push com chaves VAPID (`nl.martijndwars:web-push`) |
| Testes | JUnit 5, AssertJ, MockMvc e `node:test` para o JavaScript |
| Deploy | Docker (build em duas etapas, executando sem root) |

## Decisões técnicas

- **Dinheiro em `BigDecimal`**, sempre com 2 casas decimais. Nenhum `double` em valores.
- **Um único `Clock` no fuso de Brasília** (`RelogioConfig`). Todo "hoje" vem dele, então "vencido" não depende do fuso do servidor e os testes podem fixar a data.
- **Regra de saldo isolada** em `CalculadoraSaldo`, uma classe sem Spring e sem banco. Os pagamentos quitam os itens escolhidos e o restante quita as compras mais antigas primeiro.
- **Idempotência nos formulários**: cada envio leva uma chave única com restrição `UNIQUE` no banco. Um toque duplo em "Salvar" em conexão lenta não cria duas vendas.
- **Post/Redirect/Get** em todos os formulários, e as telas funcionam mesmo sem JavaScript: o JS só melhora a experiência (máscaras, atalhos, abrir o WhatsApp direto).
- **Segurança**: BCrypt, limite de tentativas de login por IP (5 erros em 15 minutos bloqueiam por 15 minutos), CSRF, "lembrar de mim" com token assinado em SHA-256, cookie de sessão `Secure` em produção, área `/admin` restrita por perfil, credenciais e chaves só por variáveis de ambiente, e validação de redirecionamentos contra *open redirect*.

## Estrutura

Código organizado por funcionalidade, não por camada:

```
src/main/java/br/com/caderninho/
├── cliente/        cadastro e busca (sem acento e sem diferenciar maiúsculas)
├── lancamento/     vendas fiado e pagamentos
├── saldo/          cálculo de saldo, vencidos e itens em aberto
├── cobranca/       mensagem e links do WhatsApp, validação de telefone
├── painel/         tela "Hoje"
├── extrato/        extrato público do cliente e extrato geral
├── notificacao/    agendamento e envio de Web Push
├── historico/      auditoria das alterações
├── admin/          histórico e restauração
├── seguranca/      autenticação e autorização
└── comum/, config/, configuracao/
```

## Como rodar

Pré-requisito: JDK 21 ou mais recente. O Maven Wrapper e o banco H2 vêm com o projeto.

```bash
./mvnw spring-boot:run
```

Acesse `http://localhost:8080` e entre com `mae` / `mae123`. Essas credenciais existem só no perfil de desenvolvimento.

Testes:

```bash
./mvnw test              # Java
node --test src/test/js/ # JavaScript (Node 20+)
```

Para publicar em produção (variáveis de ambiente, HTTPS, banco e instalação no celular), veja o [DEPLOY.md](DEPLOY.md).
