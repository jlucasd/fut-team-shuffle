# ⚽ Gaviões FC Sorteio

Sistema web completo para gerenciamento de sorteio de times equilibrados do Gaviões FC.

## Visão Geral

O Gaviões FC Sorteio é uma aplicação full-stack que permite:
- Cadastro e gerenciamento de jogadores (nome, posição, nível 1-5, status ativo/inativo)
- Sorteio balanceado dividindo jogadores em Time Amarelo e Time Preto
- Edição manual pós-sorteio com recálculo de médias em tempo real
- Geração de imagem PNG para compartilhamento via WhatsApp
- Histórico de sorteios anteriores
- Vários times (clubes), cada um com seus jogadores, sorteios e aniversariantes
- Aniversariantes com notificação no navegador e push nos apps Android e iOS (Firebase)

> App Android e notificações push: veja [docs/APP_ANDROID_FIREBASE.md](docs/APP_ANDROID_FIREBASE.md).
> App iOS (iPhone): veja [docs/APP_IOS.md](docs/APP_IOS.md).
> iPhone sem App Store (site na Tela de Início com push): veja [docs/PWA_IPHONE.md](docs/PWA_IPHONE.md).

## Vários times

Jogadores e sorteios pertencem a um time (`equipes`). O time ativo é escolhido no seletor da
barra de navegação e os times são gerenciados na página **Times**.

Migração dos dados existentes (automática e não destrutiva): o Hibernate (`ddl-auto: update`)
apenas cria a tabela `equipes` e a coluna `equipe_id` (nula) em `players` e `draws`; na
inicialização, o `EquipeBackfill` cria o time **Gaviões FC** e associa a ele todo registro que
ainda não tem time. Nada é apagado ou sobrescrito, e rodar de novo não muda nada.
Recomendado mesmo assim: faça um backup/branch do banco no Neon antes do primeiro deploy.

Requisições sem `equipeId` continuam funcionando (usam o time padrão), então versões antigas do
frontend seguem compatíveis durante o deploy.

## Stack Tecnológica

| Camada | Tecnologia |
|--------|-----------|
| Backend | Java 21, Spring Boot 3.x, Spring Security (JWT), Spring Data JPA |
| Frontend | React 18, TypeScript, Vite, TailwindCSS, Zustand, React Query |
| Banco de Dados | H2 (desenvolvimento), PostgreSQL 16 (produção) |
| Infraestrutura | Docker, Docker Compose, Nginx |
| Testes | JUnit 5 + jqwik (backend), Vitest + fast-check (frontend) |

## Pré-requisitos

- **Java 21** (JDK)
- **Node.js 20+** (com npm)
- **Docker** e **Docker Compose** (para ambiente completo)
- **Maven 3.9+** (wrapper incluído no projeto)

## Estrutura do Projeto

```
gavioes-fc-sorteio/
├── backend/                  # API Spring Boot
│   ├── src/main/java/        # Código fonte Java
│   ├── src/main/resources/   # Configurações (application.yml)
│   ├── src/test/             # Testes unitários e property-based
│   ├── Dockerfile            # Imagem Docker do backend
│   └── pom.xml               # Dependências Maven
├── frontend/                 # SPA React
│   ├── src/                  # Código fonte TypeScript/React
│   │   ├── components/       # Componentes reutilizáveis
│   │   ├── pages/            # Páginas (Home, Players, Draw, History)
│   │   ├── stores/           # Zustand stores
│   │   ├── services/         # Camada de API
│   │   ├── hooks/            # React Query hooks
│   │   ├── types/            # Tipos TypeScript
│   │   └── __tests__/        # Testes property-based
│   ├── Dockerfile            # Imagem Docker do frontend
│   ├── vercel.json           # Config de deploy Vercel
│   └── package.json          # Dependências npm
└── docker/
    └── docker-compose.yml    # Orquestração local completa
```

## Primeiros Passos

### Backend (Desenvolvimento)

```bash
cd backend
./mvnw spring-boot:run
```

O backend inicia na porta `8080` com perfil `dev` (H2 em memória).

Endpoints úteis:
- API: http://localhost:8080/api
- Swagger UI: http://localhost:8080/swagger-ui.html
- H2 Console: http://localhost:8080/h2-console

Credenciais **apenas do ambiente local** (perfil `dev` e Docker Compose):
- Usuário: `admin`
- Senha: `admin123`

Em produção não há senha padrão: defina `ADMIN_PASSWORD` (ou `ADMIN_PASSWORD_HASH`). Sem
nenhuma das duas, todo login é recusado.

### Esqueci minha senha

O sistema tem um único usuário, então o link "Esqueci minha senha" da tela de login envia
**sempre** um link de redefinição para o e-mail configurado em `PASSWORD_RESET_EMAIL`
(padrão `jlucasd01@gmail.com`). O link vale 30 minutos e só pode ser usado uma vez; ao abri-lo,
a tela **Nova senha** grava a senha escolhida no banco (BCrypt), e ela passa a valer **no lugar**
de `ADMIN_PASSWORD` / `ADMIN_PASSWORD_HASH`. Para voltar à senha do ambiente, apague a linha
da tabela `credencial_admin`.

O envio precisa de um SMTP. Com o Gmail (conta com verificação em duas etapas ativa):

1. Acesse <https://myaccount.google.com/apppasswords>, crie uma senha de app chamada
   "Gavioes FC" e copie os 16 caracteres.
2. No Render, defina `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, `MAIL_USERNAME=<seu
   gmail>` e `MAIL_PASSWORD=<senha de app>`.

Sem `MAIL_HOST`, o botão informa que o envio de e-mail não está configurado.

### Frontend (Desenvolvimento)

```bash
cd frontend
npm install
npm run dev
```

O frontend inicia na porta `5173` com proxy para o backend.

Acesse: http://localhost:5173

### Executar Testes

**Backend:**
```bash
cd backend
./mvnw test
```

**Frontend:**
```bash
cd frontend
npm test
```

## Docker Compose (Ambiente Completo)

Para rodar a aplicação completa com PostgreSQL:

```bash
cd docker
docker compose up --build
```

Serviços:
- **Frontend**: http://localhost:5173
- **Backend**: http://localhost:8080
- **PostgreSQL**: localhost:5432

Para parar:
```bash
docker compose down
```

Para limpar dados persistidos:
```bash
docker compose down -v
```

## Deploy

### Frontend (Vercel)

1. Conecte o repositório ao Vercel
2. Configure:
   - **Framework Preset**: Vite
   - **Root Directory**: `frontend`
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
3. Defina variável de ambiente:
   - `VITE_API_BASE_URL`: URL do backend em produção (ex: `https://api.gavioes-fc.com`)
4. O arquivo `vercel.json` já configura rewrites para SPA

### Backend (Qualquer host Java)

1. Build do JAR:
   ```bash
   cd backend
   ./mvnw clean package -DskipTests
   ```

2. Execute com variáveis de ambiente:
   ```bash
   java -jar target/sorteio-0.0.1-SNAPSHOT.jar \
     --spring.profiles.active=prod \
     --DB_HOST=seu-host-postgres \
     --DB_PORT=5432 \
     --DB_NAME=gavioesfc \
     --DB_USERNAME=seu-usuario \
     --DB_PASSWORD=sua-senha \
     --JWT_SECRET=sua-chave-secreta-256-bits \
     --CORS_ORIGINS=https://seu-frontend.vercel.app
   ```

3. Ou use a imagem Docker:
   ```bash
   docker build -t gavioes-fc-backend ./backend
   docker run -p 8080:8080 \
     -e SPRING_PROFILES_ACTIVE=prod \
     -e DB_HOST=seu-host-postgres \
     -e DB_USERNAME=seu-usuario \
     -e DB_PASSWORD=sua-senha \
     -e JWT_SECRET=sua-chave-secreta \
     -e CORS_ORIGINS=https://seu-frontend.vercel.app \
     gavioes-fc-backend
   ```

## Algoritmo de Sorteio

O algoritmo de balanceamento segue estes passos:

1. Separa goleiros dos jogadores de linha
2. Embaralha todos os jogadores (shuffle)
3. Ordena jogadores de linha por nível (decrescente)
4. Distribui alternadamente entre os times
5. Calcula diferença de médias
6. Se diferença > 0.5: realiza trocas binárias entre jogadores de nível próximo
7. Atribui 1 goleiro por time (quando 2+ disponíveis)
8. Número ímpar → último jogador vai para Reserva
9. Retorna resultado com flag "equilibrado" (diferença ≤ 0.5)

## Variáveis de Ambiente

### Backend

| Variável | Descrição | Padrão |
|----------|-----------|--------|
| `SPRING_PROFILES_ACTIVE` | Perfil ativo (dev/prod) | `dev` |
| `DB_HOST` | Host do PostgreSQL | `localhost` |
| `DB_PORT` | Porta do PostgreSQL | `5432` |
| `DB_NAME` | Nome do banco | `gavioesfc` |
| `DB_USERNAME` | Usuário do banco | `gavioesfc` |
| `DB_PASSWORD` | Senha do banco | `gavioesfc` |
| `JWT_SECRET` | Chave secreta para JWT (mín. 256 bits) | — |
| `JWT_EXPIRATION` | Tempo de expiração do token (ms) | `86400000` |
| `CORS_ORIGINS` | Origens permitidas (CORS) | `http://localhost:5173` |
| `SERVER_PORT` | Porta do servidor | `8080` |
| `ADMIN_USERNAME` | Usuário do login | `admin` |
| `ADMIN_PASSWORD` | Senha do login (produção: obrigatória se não houver hash) | — (`admin123` só no perfil dev) |
| `ADMIN_PASSWORD_HASH` | Alternativa: hash BCrypt da senha (tem prioridade sobre `ADMIN_PASSWORD`) | — |
| `PASSWORD_RESET_EMAIL` | Destino do link de "Esqueci minha senha" | `jlucasd01@gmail.com` |
| `PASSWORD_RESET_MINUTES` | Validade do link de redefinição | `30` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP usado para enviar o link (vazio desliga o envio) | — / `587` |
| `MAIL_FROM` | Remetente do e-mail | igual a `MAIL_USERNAME` |
| `FRONTEND_URL` | Base do link de redefinição; vazio usa a origem da requisição (uma das `CORS_ORIGINS`) | — |
| `FIREBASE_CREDENTIALS` | JSON da conta de serviço do Firebase (cru ou base64); vazio desliga o push | — |
| `CRON_SECRET` | Segredo do disparo externo `POST /api/notificacoes/aniversarios/disparar` | — |
| `BIRTHDAY_TIME` | Hora (HH:mm) a partir da qual o push diário de aniversários é enviado | `07:00` |
| `BIRTHDAY_ZONE` | Fuso do push diário | `America/Sao_Paulo` |

### Frontend

| Variável | Descrição | Padrão |
|----------|-----------|--------|
| `VITE_API_BASE_URL` | URL base da API | `http://localhost:8080` |
| `VITE_FIREBASE_API_KEY`, `VITE_FIREBASE_PROJECT_ID`, `VITE_FIREBASE_MESSAGING_SENDER_ID`, `VITE_FIREBASE_APP_ID` | Config do app Web do Firebase (web push / PWA) | — |
| `VITE_FIREBASE_VAPID_KEY` | Chave pública "Web Push" do Firebase | — |

## Licença

Projeto privado — Gaviões FC.
