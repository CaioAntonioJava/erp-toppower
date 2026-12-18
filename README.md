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

## Dependências para executar o ERP

Escolha **[Docker](#rodando-com-docker)** para subir os três serviços juntos ou **[desenvolvimento local](#desenvolvimento-local-sem-docker)** para executar o backend e o frontend em terminais separados.

| Ferramenta | Com Docker | Sem Docker |
|---|---|---|
| Git | Para clonar o repositório | Para clonar o repositório |
| Docker Desktop ou Docker Engine com Compose v2 | Obrigatório, com suporte a contêineres Linux | Dispensável |
| JDK 17 | Incluído na imagem de build | Obrigatório, com `java` e `javac` no PATH |
| Maven 3.9 | Incluído na imagem de build | O wrapper do projeto baixa o Maven 3.9.16 |
| MySQL Server 8.0 | Serviço `db` do Compose | Servidor em execução e cliente `mysql` para os comandos abaixo |
| Node.js e npm | Imagem Node 20 Alpine | Recomendado Node 24 com npm. Testado com Node 24.19.0 e npm 11.17.0 |
| nginx | Incluído na imagem do frontend | O Vite serve o frontend em desenvolvimento |

Para usar o conjunto de ferramentas do frontend, incluindo jsdom e jest-dom, escolha Node 22.13+ da série 22 ou Node 24. O Dockerfile usa Node 20 para compilar a interface e não executa a suíte de testes. Na primeira instalação, tenha acesso à internet para baixar as dependências do Maven Central e do npm e, com Docker, as imagens do Docker Hub. Use um navegador atualizado para acessar o ERP.

### Bibliotecas instaladas automaticamente

O [pom.xml](backend/pom.xml) define as dependências Java. O [package.json](frontend/package.json) e o [package-lock.json](frontend/package-lock.json) definem as dependências JavaScript e suas versões exatas. Use os comandos de instalação abaixo para incluir também as dependências transitivas.

| Função | Bibliotecas e ferramentas |
|---|---|
| API e persistência | Spring Boot 4.1.0, Spring MVC, Spring Data JPA, Hibernate, Validation, MySQL Connector/J |
| Autenticação e documentação | Spring Security, JJWT 0.12.6 (API, implementação e Jackson), SpringDoc OpenAPI com Swagger UI 2.8.0 |
| PDFs e arquivos | Thymeleaf, OpenHTMLtoPDF 1.0.10 (Core e PDFBox), Apache Commons IO 2.16.1, Jackson XML |
| Desenvolvimento e testes Java | Lombok, Spring Boot DevTools, starters de teste JPA e Web MVC, JUnit e Mockito |
| Interface | React e React DOM 19, React Router DOM 7, Axios, Lucide React, Tailwind CSS 4 |
| Compilação e tipos | Vite 8, plugins de React e Tailwind para Vite, TypeScript 6, tipos de Node, React e React DOM |
| Testes e lint do frontend | Vitest 4, jsdom 29, Testing Library React, jest-dom e oxlint |

A [base de CEPs](backend/src/main/resources/cep/ceps_brasil.csv) acompanha o projeto. A geração de PDFs roda no backend. Ambos funcionam sem contratar serviços externos.

### Obter o código

```bash
git clone --branch feat/cash-flow https://github.com/CaioAntonioJava/erp-toppower.git
cd erp-toppower
```

### Gerar o segredo JWT

Gere um segredo exclusivo e copie o resultado para `JWT_SECRET` no arquivo de ambiente da opção escolhida. No PowerShell, use o exemplo em [.env.example](.env.example). Em sistemas com OpenSSL, execute `openssl rand -base64 48`. Com Node instalado, também é possível usar o comando abaixo.

```bash
node -e "console.log(require('node:crypto').randomBytes(48).toString('base64'))"
```

## Desenvolvimento local (sem Docker)

### 1. Preparar o banco

Confirme as versões com `java -version`, `javac -version`, `node -v`, `npm -v` e `mysql --version`. Se necessário, configure `JAVA_HOME` para a pasta do JDK 17. Inicie o MySQL na porta 3306. Para uma instalação nova, entre com `mysql -u root -p` e execute uma vez:

```sql
CREATE DATABASE `erp-toppower-api` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'erp_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP
ON `erp-toppower-api`.* TO 'erp_app'@'localhost';
```

Guarde a senha retornada pelo MySQL. Se o banco e a conta já existirem, confira as permissões e use a senha cadastrada.

### 2. Configurar e iniciar a API

Na raiz, copie [backend/.env.example](backend/.env.example) para `backend/.env` com `cp backend/.env.example backend/.env` ou `Copy-Item backend/.env.example backend/.env` no PowerShell. Preencha os campos abaixo, substituindo os valores entre sinais de menor e maior. O Spring lê esse arquivo como propriedades Java, sem aspas em volta dos valores.

```dotenv
DB_HOST=localhost
DB_PORT=3306
DB_NAME=erp-toppower-api
DB_USERNAME=erp_app
DB_PASSWORD=<senha-gerada-pelo-mysql>
JWT_SECRET=<segredo-gerado>
APP_BOOTSTRAP_ADMIN_PASSWORD=<senha-exclusiva-de-pelo-menos-8-caracteres>
APP_BOOTSTRAP_MANAGER_PASSWORD=<outra-senha-de-pelo-menos-8-caracteres>
```

No primeiro terminal, entre em `backend/` e execute o comando do seu sistema. Mantenha o processo aberto.

| Sistema | Iniciar API | Testar | Gerar JAR |
|---|---|---|---|
| Windows PowerShell | `.\mvnw.cmd spring-boot:run` | `.\mvnw.cmd test` | `.\mvnw.cmd package` |
| Linux e macOS | `sh ./mvnw spring-boot:run` | `sh ./mvnw test` | `sh ./mvnw package` |

A API escuta em [localhost:8081](http://localhost:8081/swagger-ui.html). A primeira inicialização cria o esquema e pode demorar durante a importação dos CEPs. Os testes de integração usam MySQL. Consulte [Testes de concorrência](#testes-de-concorrência) antes de rodar a suíte ou empacotar o JAR com testes.

### 3. Iniciar a interface

Em outro terminal, a partir da raiz:

```bash
cd frontend
npm ci
npm run dev
```

Abra [localhost:5173](http://localhost:5173) e entre com `admin@toppower.com.br` e a senha inicial configurada. Deixe `VITE_API_URL` vazia para o Vite encaminhar `/api` ao backend em `localhost:8081`. Para verificar o frontend, execute `npm run lint`, `npm test` e `npm run build` dentro de `frontend/`.

## Rodando com Docker

Verifique se o Docker está em execução com `docker info` e confirme a instalação do Compose com `docker compose version`. Reserve as portas 8080 e 8081.

### 1. Configurar o ambiente

Após [obter o código](#obter-o-código), execute na raiz do projeto:

```bash
cp .env.example .env
```

No PowerShell, use `Copy-Item .env.example .env`. O Compose lê o `.env` da raiz. Preencha os campos abaixo com senhas distintas e o segredo JWT gerado anteriormente.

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
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

Na primeira vez o Docker baixa as imagens base, compila o backend (Maven) e o frontend (Vite) dentro dos containers, e sobe os 3 serviços. O MySQL sobe primeiro; o backend aguarda o banco ficar saudável antes de iniciar.

### Banco inicial

O Hibernate cria as tabelas, os índices e as restrições das entidades. Em seguida, o Spring executa `V1__organizacoes_iniciais.sql`, que cadastra a Top Power Engenharia e a Top Power Materiais por CNPJ. O script preserva os cadastros existentes e pode ser executado novamente.

Em bancos existentes, `V2__campos_opcionais_vendedores.sql` permite deixar o CPF e o e-mail de vendedores em branco. Apenas o nome completo é obrigatório no cadastro de vendedores.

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

Use um MySQL 8 local descartável com o schema `erp_toppower_teste`. Defina no ambiente do processo `DB_HOST=127.0.0.1`, `DB_PORT`, `DB_NAME=erp_toppower_teste`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_BOOTSTRAP_ENABLED=false` e `CEP_AUTO_IMPORT=false`. Em `backend/`, execute `sh ./mvnw test` (Windows `.\mvnw.cmd test`). A suíte `ConcorrenciaMySqlTest` só roda com esse nome de banco e confirma transações reais. Use um banco vazio para cada execução.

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
