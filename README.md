# Sistema de Chamados do IFRN — versão 2

API REST da disciplina DSC para registrar suporte e acompanhar atendimento.
Java 21, Spring Boot 4, JPA, PostgreSQL 17, Flyway, MapStruct, Spring Security/JWT.

## Executar

Com Docker Desktop iniciado, internet para downloads iniciais e porta 8080 livre:

```bash
git clone https://github.com/llwkascarvalho/sistema-chamados-ifrn.git
cd sistema-chamados-ifrn
docker compose up --build
```

O Compose aguarda a saúde do banco e aplica migrations. A API responde em
`http://localhost:8080`. Não é necessário instalar Java, criar tabelas ou `.env`.
Confira `docker compose ps` e `docker compose logs --tail=50 api`.
O banco não publica 5432 no computador. O volume mantém dados após
`docker compose down`. Após alterar código, execute novamente com `--build`.

## Login e perfis

O seed cria ADMIN com email `admin@ifrn.local` e senha inicial `Admin@123`.
Credenciais de desenvolvimento; personalização opcional em `.env.example`.
No PowerShell:

```powershell
$body = @{ email = "admin@ifrn.local"; senha = "Admin@123" } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/auth/login" -ContentType "application/json" -Body $body
$headers = @{ Authorization = "Bearer $($login.token)" }
Invoke-RestMethod -Uri "http://localhost:8080/setores" -Headers $headers
```

Login retorna `token`, `tipo` (`Bearer`) e `expiraEm`. Envie
`Authorization: Bearer <token>` em todas as rotas protegidas. Sem token,
`/setores` agora retorna 401. Somente POST `/auth/registrar` e `/auth/login` são públicos.
O registro recebe `nome`, `email`, `matricula`, `senha` e sempre cria SOLICITANTE.
ADMIN cria técnicos via POST `/usuarios`, incluindo `tipo: "TECNICO"` e `setorId`.
Senhas são armazenadas com BCrypt e não são expostas nas respostas.

## Demonstrar o fluxo completo

Importe [sistema-chamados-v2.postman_collection.json](sistema-chamados-v2.postman_collection.json)
no Postman e execute inteira, em ordem, no **Collection Runner**.
São 53 requisições cobrindo as 27 combinações de rota/método:

1. Registro e login de solicitantes e ADMIN.
2. ADMIN cria setores, categorias e técnicos da demonstração.
3. Solicitante abre chamado; técnico do setor assume, registra interação e resolve.
   O solicitante também interage e consulta o histórico.
4. Cancelamento, manutenção de cadastros, filtros e paginação.
5. Erros esperados 400/401/403/404/409, incluindo outro dono, outro setor e inativo.

Tokens e IDs são automáticos, sem depender dos IDs do seed. Cada execução gera
emails e siglas novos. Históricos permanecem no banco; somente o técnico criado
pela demonstração é desativado ao final. Os títulos indicam os status esperados.
As verificações incluem identidade, estado, histórico e ausência de senha na resposta.
Ajuste `baseUrl`, `adminEmail`, `adminSenha` se necessário; a senha dos usuários
de demonstração é `Chamados@123`. Com Newman instalado:

```bash
newman run sistema-chamados-v2.postman_collection.json --bail
```

[requisicoes.http](requisicoes.http) oferece os mesmos pedidos no REST Client
(VS Code). Execute em ordem; tokens e IDs são lidos de respostas nomeadas.
Assumir/cancelar não recebem corpo; resolver recebe `solucao`; interagir, `texto`.
Quem age vem do token, sem enviar solicitanteId, tecnicoId ou autorId no corpo.

## Endpoints e permissões

| Método e caminho | Acesso |
| --- | --- |
| POST `/auth/registrar`, `/auth/login` | Público |
| GET `/setores`, `/setores/{id}`, `/setores/{id}/categorias` | Autenticado |
| POST `/setores`; PUT/DELETE `/setores/{id}` | ADMIN |
| GET `/categorias`, `/categorias/{id}` | Autenticado |
| POST `/categorias`; PUT/DELETE `/categorias/{id}` | ADMIN |
| POST/GET `/usuarios`; GET/PUT/PATCH `/usuarios/{id}` | ADMIN; PATCH parcial |
| PATCH `/usuarios/{id}/desativar` | ADMIN; desativa técnico |
| POST `/chamados` | SOLICITANTE, em seu próprio nome |
| GET `/chamados`, `/chamados/{id}` | ADMIN: todos; SOLICITANTE: próprios; TECNICO: setor |
| GET `/usuarios/{id}/chamados` | ADMIN: qualquer usuário; demais: próprio ID |
| PATCH `/chamados/{id}/assumir` | TECNICO do setor; ABERTO |
| PATCH `/chamados/{id}/resolver` | TECNICO atribuído do setor; EM_ATENDIMENTO |
| PATCH `/chamados/{id}/cancelar` | Próprio SOLICITANTE; ABERTO |
| POST `/chamados/{id}/interacoes` | Solicitante ou técnico atribuído; não encerrado |

Na lista geral, técnicos veem chamados do setor mesmo sem atribuição. Na rota
por usuário, consultam os atribuídos a eles e pertencentes ao setor atual.
Criações retornam 201, consultas/atualizações 200 e exclusões 204.
O detalhe inclui nomes e interações; listagens usam resumo sem todo o histórico.

## Paginação e filtros

Todas as listagens aceitam `page`, `size` e `sort`. A página inicial é 0, o tamanho
padrão é 10 e o máximo é 50. A resposta inclui `content`, `number`, `size`,
`totalElements` e `totalPages`.

| Listagem | Filtros opcionais |
| --- | --- |
| `/setores` | `nome` |
| `/categorias` | `nome`, `setorId` |
| `/setores/{id}/categorias` | `nome` |
| `/usuarios` | `nome`, `tipo`, `setorId` |
| `/chamados` | `status`, `prioridade`, `setorId`, `categoriaId`, `solicitanteId`, `tecnicoId`, `dataInicio`, `dataFim` |
| `/usuarios/{id}/chamados` | `status` |

Os filtros se combinam; os omitidos são ignorados. A busca por nome usa trecho
e não diferencia maiúsculas de minúsculas. As datas usam formato ISO com horário,
como `2026-10-01T00:00:00`; ambos os limites são inclusivos e podem ser usados
separadamente. Um início posterior ao fim retorna 400.

Prioridades: `BAIXA`, `MEDIA`, `ALTA`. Status: `ABERTO`, `EM_ATENDIMENTO`,
`RESOLVIDO`, `CANCELADO`. Tipos de usuário: `ADMIN`, `SOLICITANTE`, `TECNICO`.
A consulta por usuário retorna os chamados abertos pelo solicitante ou os
atribuídos ao técnico.

Filtros não ampliam o acesso do perfil; tentar consultar outro dono ou setor
fora do escopo permitido retorna 403.

## Estados, erros e persistência

Chamados nascem ABERTO com data do sistema e prioridade MEDIA se omitida.
Fluxos: `ABERTO → EM_ATENDIMENTO → RESOLVIDO` ou `ABERTO → CANCELADO`.
Encerrados bloqueiam ações e interações. Setores/categorias com chamados não
podem ser excluídos; demais vínculos também são preservados.

Erros JSON têm `timestamp`, `status`, `mensagem`, `caminho`:

- 400: entrada inválida ou intervalo invertido.
- 401: autenticação ausente/inválida, token expirado ou usuário inativo.
- 403: perfil sem permissão, outro dono ou outro setor.
- 404: recurso inexistente.
- 409: conflito de negócio/integridade, email duplicado ou estado incompatível.

O Compose fornece DB_URL, DB_USERNAME, DB_PASSWORD. Opcionalmente copie
[.env.example](.env.example) para `.env`:

| Variável | Padrão |
| --- | --- |
| JWT_SECRET | Vazio: entrypoint gera chave aleatória a cada início |
| JWT_EXPIRATION | 3600 segundos |
| ADMIN_EMAIL | admin@ifrn.local |
| ADMIN_PASSWORD | Admin@123; somente criação inicial |

Sem chave própria, reiniciar a API invalida tokens anteriores: faça login novamente.
Para manter assinatura entre reinícios, forneça chave própria de ao menos 32 bytes.
Valores reais ficam fora do Git. Alterar senha no ambiente não redefine ADMIN existente.

Flyway aplica migrations em `src/main/resources/db/migration`: V1 cria cinco tabelas;
V2 insere dados iniciais; V3 adiciona senha, ativo e permite ADMIN. AdminSeed cria
o administrador. Atualizar da v1 preserva registros: os quatro usuários originais
recebem `Chamados@123` com BCrypt; outros antigos ficam inativos. Não apague o
volume: a V3 realiza a mudança uma única vez.
Migrations aplicadas são imutáveis; correções entram em nova versão. O Flyway
valida checksums em `flyway_schema_history`. Hibernate usa `ddl-auto=validate`;
`ddl-auto=update` não substitui o histórico explícito e versionado.

## Organização e testes

Controllers recebem DTOs; Services aplicam regras; Repositories acessam dados.
Injeção por construtores. MapStruct gera mappers em `target/generated-sources/annotations`.
Segurança combina filtro JWT, sessão STATELESS, regras por URL e `@PreAuthorize`.
Perfil e estado ativo são consultados no banco em cada requisição.

Suíte completa: JDK 21 e PostgreSQL separado do banco da aplicação. Uma opção:

```bash
docker run --name chamados-testes -e POSTGRES_DB=chamados_testes -e POSTGRES_USER=chamados -e POSTGRES_PASSWORD=chamados_local -p 15432:5432 -d postgres:17
docker exec chamados-testes pg_isready -U chamados -d chamados_testes
```

Quando aceitar conexões, no PowerShell:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:15432/chamados_testes"
$env:DB_USERNAME = "chamados"
$env:DB_PASSWORD = "chamados_local"
.\mvnw.cmd clean verify
```

Se já existir, use `docker start chamados-testes`. Linux/macOS: `./mvnw clean verify`
e `export` para as variáveis. Testes transacionais desfazem os dados; migrations
e ADMIN inicial permanecem. Docker build usa `-DskipTests`; testes com PostgreSQL
são executados separadamente.
