# Como colocar o Caderninho no ar

Guia para publicar o sistema numa hospedagem e instalar no celular.

## 1. O que a hospedagem precisa ter

| Requisito | Por quê |
|---|---|
| **HTTPS** (cadeado no endereço) | Login seguro e notificações push: o Chrome só permite push em HTTPS. |
| **PostgreSQL com backup diário automático** | Perder um fiado é o pior que pode acontecer. **Confira que o backup está ativo antes de usar dados reais.** |
| **Plano que não "dorme"** | Planos gratuitos desligam o servidor quando ninguém acessa. Desligado, ele não manda as notificações agendadas. |
| Rodar Docker *ou* Java 21 | O projeto tem `Dockerfile`. Sem Docker, basta `java -jar`. |
| Fuso horário | **Não importa.** O app usa o relógio de Brasília internamente (`RelogioConfig`). |

Um VPS pequeno ou um plano básico pago (~R$ 25–50/mês) resolve.

## 2. Variáveis de ambiente

Todas são **obrigatórias** no perfil `prod`. Se faltar alguma, a aplicação não sobe e mostra o nome da variável que falta (o teste `PerfilProdTest` garante isso).

| Variável | O que é | Exemplo |
|---|---|---|
| `DATABASE_URL` | Endereço JDBC do PostgreSQL | `jdbc:postgresql://host:5432/caderninho` |
| `DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME` | Alternativa ao `DATABASE_URL`: o endereço é montado a partir das partes (porta padrão 5432) | `dpg-xxxx`, `5432`, `caderninho` |
| `DATABASE_USERNAME` | Usuário do banco | `caderninho` |
| `DATABASE_PASSWORD` | Senha do banco | (gerada pela hospedagem) |
| `CADERNINHO_USUARIO` | Login da conta do açougue | `acougue` |
| `CADERNINHO_SENHA` | Senha da conta do açougue | escolha uma senha forte |
| `CADERNINHO_ADMIN_USUARIO` | Seu login de administrador | `admin` |
| `CADERNINHO_ADMIN_SENHA` | Sua senha de administrador | outra senha forte, diferente |
| `CADERNINHO_REMEMBER_KEY` | Chave secreta do "continuar conectado" | 40+ caracteres aleatórios |
| `VAPID_PUBLIC_KEY` | Chave pública das notificações | ver abaixo |
| `VAPID_PRIVATE_KEY` | Chave privada das notificações (**segredo**) | ver abaixo |
| `VAPID_SUBJECT` | Seu contato, exigido pelo protocolo de push | `mailto:seu-email@exemplo.com` |

> **Atenção ao `DATABASE_URL`:** muitas hospedagens (Render, Railway, Heroku) mostram o endereço do banco no formato `postgres://usuario:senha@host:5432/banco`. Esse formato **não funciona** aqui: monte o endereço JDBC `jdbc:postgresql://host:5432/banco` e coloque o usuário e a senha em `DATABASE_USERNAME` e `DATABASE_PASSWORD`. Se o `DATABASE_URL` faltar ou estiver no formato errado, o erro no log é `'url' must start with "jdbc"`.

Se você trocar `CADERNINHO_REMEMBER_KEY`, todos os celulares precisam fazer login de novo.

### Gerar as chaves VAPID (uma vez só)

Na IDE, abra `src/main/java/br/com/caderninho/ferramentas/GerarChavesVapid.java` e clique em **Run** no `main`.
Ele imprime duas linhas, `VAPID_PUBLIC_KEY=...` e `VAPID_PRIVATE_KEY=...`. Copie para as variáveis da hospedagem.

**Não troque as chaves depois.** Se trocar, cada celular precisa tocar em "Ativar notificações" de novo.
A chave privada nunca deve ir para o Git.

## 3. Publicar

### No Render (Blueprint)

O arquivo `render.yaml` cria o servidor e o banco já conectados. As variáveis do banco
(`DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`) e a
`CADERNINHO_REMEMBER_KEY` são preenchidas pelo próprio Render.

1. No painel do Render: **New → Blueprint** e escolha este repositório.
2. Preencha as variáveis pedidas: usuários e senhas, e as chaves VAPID (ver acima).
3. **Apply**. O primeiro build leva alguns minutos.

No plano gratuito o servidor "dorme" depois de um tempo sem acesso (o primeiro acesso seguinte é lento)
e as notificações agendadas não saem enquanto ele dorme. O banco gratuito expira após 30 dias, com
14 dias para passar a um plano pago sem perder os dados. Para uso diário, mude os dois para planos pagos.

### Com Docker

```bash
docker build -t caderninho .
docker run -d --name caderninho -p 8080:8080 \
  -e DATABASE_URL=... -e DATABASE_USERNAME=... -e DATABASE_PASSWORD=... \
  -e CADERNINHO_USUARIO=... -e CADERNINHO_SENHA=... \
  -e CADERNINHO_ADMIN_USUARIO=... -e CADERNINHO_ADMIN_SENHA=... \
  -e CADERNINHO_REMEMBER_KEY=... \
  -e VAPID_PUBLIC_KEY=... -e VAPID_PRIVATE_KEY=... -e VAPID_SUBJECT=mailto:... \
  --restart unless-stopped caderninho
```

O HTTPS fica num proxy na frente (Caddy, Nginx ou o da própria hospedagem). O app lê os cabeçalhos
`X-Forwarded-*` (`server.forward-headers-strategy: framework`), então os links de extrato saem com `https://`.

### Sem Docker

```bash
./mvnw clean package
java -Dspring.profiles.active=prod -jar target/caderninho-0.0.1-SNAPSHOT.jar
```

As tabelas são criadas sozinhas na primeira vez (Flyway).

## 4. Conferir depois do deploy

1. Abrir o endereço e entrar com a conta do açougue.
2. Em **Ajustes**, tocar em **Ativar notificações neste celular**.
3. Entrar com a conta de **admin** e, em Ajustes, tocar em **Enviar notificação de teste**. A notificação deve chegar.
4. Cadastrar um cliente de teste com o seu WhatsApp, lançar uma venda vencida e tocar em **Cobrar**. O WhatsApp deve abrir com a mensagem pronta.
5. Excluir o cliente de teste.
6. **Confirmar no painel da hospedagem que o backup diário do banco está ligado.**

## 5. Instalar no celular (Android)

1. No celular dela, abrir o **Chrome** e entrar no endereço do Caderninho.
2. Fazer login com a conta do açougue. Deixar marcado **Continuar conectado**.
3. Tocar no menu **⋮** (três pontinhos, no canto de cima) → **Adicionar à tela inicial** → **Instalar**.
4. Abrir pelo ícone novo do **Caderninho** na tela inicial.
5. Ir em **Ajustes** → **Ativar notificações neste celular** → **Permitir**.
6. Repetir os passos 1 a 5 no celular do pai, se ele também for usar.

Se as notificações não chegarem: Configurações do Android → Apps → Chrome → Notificações → ativado.
