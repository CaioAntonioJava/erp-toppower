# ERP TopPower

Sistema ERP da TopPower — backend Spring Boot (Java 17) + frontend React/Vite + MySQL 8.

## Stack

| Camada | Tecnologia |
|--------|------------|
| Backend | Spring Boot 4.1 / Java 17 / Maven |
| Frontend | React 19 + Vite + TypeScript + Tailwind |
| Banco | MySQL 8.0 |
| PDFs | Thymeleaf + OpenHTMLtoPDF |
| Auth | JWT (JJWT 0.12) |

## Módulos do sistema

O acesso aos painéis é controlado por permissão de módulo (`MODULE_*`), definida
no cadastro de usuários (admins têm tudo):

- **Cadastros**: empresas (PJ), clientes (PF), fornecedores, vendedores, produtos,
  transportadoras, catálogo de serviços (com categorias)
- **Comercial**: propostas comerciais (cotação/PDF), propostas técnicas (PDF),
  pedidos de venda (PDF), contratos (com cláusulas e PDF)
- **Financeiro**: contas a receber, contas a pagar, boletos, importação de NF-e
  (compra), fluxo de caixa (consolida pagamentos recebidos/pagos),
  financeiro de contratos (controle de gastos/recebimentos por contrato:
  controle criado automaticamente ao gerar o contrato, lançamentos
  RECEBIDO/MATERIAL/COMBUSTIVEL/REFEIÇÃO/PEDÁGIO/TERCEIROS/OUTROS/SALÁRIOS)
- **Administração**: usuários, organizações (empresas emissoras para os PDFs)

## Desenvolvimento local (sem Docker)

Requisitos: Java 17, MySQL 8 local e Node 20+. Convenções detalhadas em
[`AGENTS.md`](AGENTS.md).

```bash
# Backend (a partir de backend/, com MySQL configurado e backend/.env)
./mvnw spring-boot:run      # http://localhost:8081 (Swagger: /swagger-ui.html)
./mvnw test                 # testes unitários

# Frontend (a partir de frontend/)
npm ci
npm run dev                 # http://localhost:5173 (proxy /api -> :8081)
npm test                    # Vitest + Testing Library
npm run lint                # oxlint
npm run build               # tsc -b && vite build -> dist/
```

## Rodando com Docker

Pré-requisito: **Docker Desktop** instalado e em execução.

### 1. Clonar e configurar

```bash
git clone https://github.com/CaioAntonioJava/erp-toppower.git
cd erp-toppower

# Criar o arquivo de variáveis a partir do template
cp .env.example .env
```

Edite o `.env` e preencha:

```env
DB_ROOT_PASSWORD=<senha-administrativa-do-mysql>
DB_USERNAME=erp_app
DB_PASSWORD=<senha-exclusiva-da-aplicacao>
JWT_SECRET=<secret-gerado-com-openssl-rand-base64-48>
APP_BOOTSTRAP_ADMIN_PASSWORD=<uma-senha-exclusiva-para-o-administrador>
APP_BOOTSTRAP_MANAGER_PASSWORD=<uma-senha-exclusiva-para-o-gerente>
```

Na primeira inicialização com a tabela de usuários vazia, defina as duas senhas com pelo menos 8 caracteres cada. Depois, gerencie as senhas no ERP. Reiniciar a aplicação preserva as credenciais e os vínculos existentes.

> ⚠️ O `.env` está no `.gitignore` e **não** deve ser commitado (contém segredos).

### Atualização de volumes MySQL existentes

O MySQL cria o usuário do ERP automaticamente apenas em volumes novos. Para atualizar um volume antigo que usava `root`, faça backup, mantenha a senha administrativa anterior em `DB_ROOT_PASSWORD` e reserve `DB_PASSWORD` para a nova conta. Se o serviço estiver parado, inicie apenas o banco com `docker compose up -d db`. Antes de subir o backend, abra o cliente administrativo com `docker compose exec db mysql -u root -p` e execute o SQL abaixo uma vez, adaptando o banco se necessário.

```sql
CREATE USER 'erp_app'@'%' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP
ON `erp-toppower-api`.* TO 'erp_app'@'%';
```

Guarde a senha gerada em `DB_PASSWORD` no arquivo local, entre aspas simples para impedir interpolação pelo Compose. Se a conta já existir, confira as permissões e use a senha cadastrada. O Hibernate ainda atualiza o esquema na inicialização, por isso a aplicação precisa de permissões de DDL apenas nesse banco. Em desenvolvimento sem Docker, configure o mesmo usuário em `backend/.env`. Preserve o volume existente.

### 2. Subir o projeto

```bash
docker compose up -d --build
```

Na primeira vez o Docker baixa as imagens base, compila o backend (Maven) e o frontend (Vite) dentro dos containers, e sobe os 3 serviços. O MySQL sobe primeiro; o backend aguarda o banco ficar saudável antes de iniciar.

### Banco inicial

O Hibernate cria as tabelas, os índices e as restrições das entidades. Em seguida, o Spring executa `V1__organizacoes_iniciais.sql`, que cadastra a Top Power Engenharia e a Top Power Materiais por CNPJ. O script preserva os cadastros existentes e pode ser executado novamente.

O bootstrap cria o administrador global `admin@toppower.com.br` e o gerente `caio@toppower.com.br`, com acesso às duas empresas. Os demais cadastros e lançamentos começam vazios. Para criar os usuários por outro processo, defina `APP_BOOTSTRAP_ENABLED=false`.

Quando a tabela de CEPs está vazia, o backend importa automaticamente a base de referência incluída no projeto. O preenchimento de endereços fica disponível ao fim da carga. Para conferir o total, use `GET /api/v1/ceps/count` como administrador. Para optar pela carga manual, defina `CEP_AUTO_IMPORT=false` e use `POST /api/v1/ceps/import` como administrador.

### 3. Acessar

| Serviço | URL |
|---------|-----|
| Aplicação (frontend) | http://localhost:8080 |
| Swagger UI (API) | http://localhost:8081/swagger-ui.html |
| OpenAPI JSON | http://localhost:8081/v3/api-docs |

## Pagamentos, estornos e estoque

O registro de pagamentos aceita `chaveOperacao` (UUID). Reutilize a chave ao reenviar a mesma operação na mesma conta. Uma chave com dados diferentes gera conflito. O estorno pela rota DELETE de pagamentos aceita o corpo JSON `{"motivo":"Lançamento incorreto"}`. O histórico mantém o pagamento, o autor e os dados do estorno. Saldos, fluxo de caixa e relatórios desconsideram pagamentos estornados. Comprovantes permanecem vinculados ao lançamento original.

Antes da atualização, confira se há mais de um estorno para uma única saída de estoque. Caso a consulta retorne linhas, concilie esses registros antes de aplicar o índice de unicidade. Não apague o histórico.

```sql
SELECT reversal_of_id, COUNT(*) AS quantidade
FROM stock_movements
WHERE reversal_of_id IS NOT NULL
GROUP BY reversal_of_id
HAVING COUNT(*) > 1;
```

O Hibernate adiciona as colunas opcionais ao iniciar. Lançamentos antigos sem data de estorno continuam válidos. Arquivos antigos sem nome gravado no banco são localizados pelo ID somente se houver uma correspondência única. Estornos e duplicidades anteriores à atualização exigem conferência dos registros e backups.

### Testes de concorrência

Use um MySQL 8 local descartável com o schema `erp_toppower_teste`. Defina no ambiente do processo `DB_HOST=127.0.0.1`, `DB_PORT`, `DB_NAME=erp_toppower_teste`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_BOOTSTRAP_ENABLED=false` e `CEP_AUTO_IMPORT=false`. Em `backend/`, execute `./mvnw test` (Windows `.\mvnw.cmd test`). A suíte `ConcorrenciaMySqlTest` só roda com esse nome de banco e confirma transações reais. Use um banco vazio para cada execução.

## Comandos úteis

```bash
# Logs em tempo real
docker compose logs -f
docker compose logs -f backend      # só o backend

# Parar (mantém os dados)
docker compose down

# Parar e apagar os dados (banco + uploads)
docker compose down -v

# Reconstruir após mudar código
docker compose up -d --build

# Reiniciar um serviço
docker compose restart backend
```

## Portas

| Porta | Serviço |
|-------|---------|
| 8080 | Frontend (nginx) |
| 8081 | Backend (Spring Boot), acessível apenas em loopback |
| 3306 | MySQL, acessível pela rede interna do Compose |

## Persistência

- `mysql_data` — banco de dados (volume nomeado)
- `backend_uploads` — logos, anexos e comprovantes em `/app/uploads` (volume nomeado)

Ambos sobrevivem a `docker compose down`. Só são apagados com `docker compose down -v`.

## Variáveis de ambiente

| Variável | Default | Descrição |
|----------|---------|-----------|
| `DB_NAME` | `erp-toppower-api` | Nome do banco |
| `DB_ROOT_PASSWORD` | — | Senha administrativa, exclusiva do serviço MySQL |
| `DB_USERNAME` | `erp_app` | Usuário do ERP, restrito ao banco da aplicação |
| `DB_PASSWORD` | — | Senha do usuário da aplicação |
| `JWT_SECRET` | — | Secret para assinar tokens JWT |
| `JWT_EXPIRATION_HOURS` | `24` | Validade do token JWT |
| `APP_BOOTSTRAP_ENABLED` | `true` | Cria as contas iniciais quando a tabela de usuários está vazia |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | `admin@toppower.com.br` | E-mail do administrador inicial |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | — | Senha obrigatória para criar o administrador inicial |
| `APP_BOOTSTRAP_MANAGER_EMAIL` | `caio@toppower.com.br` | E-mail do gerente inicial |
| `APP_BOOTSTRAP_MANAGER_PASSWORD` | — | Senha obrigatória para criar o gerente inicial |
| `CEP_AUTO_IMPORT` | `true` | Importa os CEPs na inicialização se a tabela estiver vazia |

## Estrutura dos arquivos Docker

```
erp-toppower/
├── docker-compose.yml      # orquestra db + backend + frontend
├── .env.example            # template de variáveis (copiar para .env)
├── backend/
│   ├── Dockerfile          # build Maven (multi-stage) -> JRE 17
│   └── .dockerignore
└── frontend/
    ├── Dockerfile          # build Vite (multi-stage) -> nginx
    ├── nginx.conf          # proxy /api + SPA fallback
    └── .dockerignore
```
