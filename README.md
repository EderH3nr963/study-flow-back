# StudyFlow — Backend (MVP)

API REST para gerenciamento inteligente de estudos, permitindo organizar matérias, tópicos, sessões de estudo, revisões, simulados, projeções de calendário e acompanhamento de progresso.

---

## Stack Principal

- **Linguagem:** Java 17
- **Framework:** Spring Boot 4 (`4.1.3`)
- **Segurança:** Spring Security + JWT (`com.auth0:java-jwt`)
- **Persistência:** Spring Data JPA + PostgreSQL + Flyway (`V1__initial_schema.sql`)
- **E-mail:** Spring Boot Mail (`spring-boot-starter-mail` / `JavaMailSender` via SMTP)
- **Rate Limiting:** Bucket4j + Caffeine (com resolução de IP via `ClientIpResolver` e suporte a proxies confiáveis em CIDR)
- **Documentação da API:** SpringDoc OpenAPI / Swagger UI (desabilitado no perfil `prod`)
- **Testes:** JUnit 5, Mockito, Spring Boot Test, H2 (perfil `test`)
- **Build & Deploy:** Maven (`mvnw`), Docker, Render (`render.yaml`)

---

## Funcionalidades do MVP

- **Autenticação e Sessões (`/api/auth`):**
  - Cadastro de usuário com confirmação de e-mail por código
  - Login com emissão de tokens JWT e controle de sessão (`AuthSessionEntity`)
  - Autenticação em dois fatores (2FA) por e-mail
  - Recuperação e redefinição de senha via token enviado por e-mail
  - Rate limiting por IP, e-mail e usuário nos endpoints sensíveis
- **Perfil do Usuário:**
  - Atualização de nome e senha
  - Alteração de e-mail com verificação por código
  - Ativação e desativação do 2FA
- **Estudos e Desempenho:**
  - Matérias (`SubjectController`) e Tópicos (`TopicController`) com ordenação e movimentação
  - Configurações de estudo (`StudyConfigController`)
  - Sessões de estudo (`StudySessionController`)
  - Revisões (`ReviewController`) e Simulados (`MockExamController`)
  - Dashboard (`DashboardController`) e Projeções de calendário (`CalendarProjectionController`)

---

## Estrutura do Projeto

```text
src/main/java/com/example/demo/
├── config/          # Configurações de segurança, Flyway e OpenAPI/Swagger
├── controllers/     # Camada HTTP / endpoints REST
├── dto/             # Contratos de entrada e saída
├── entities/        # Entidades JPA
├── exceptions/      # Exceções de negócio e GlobalExceptionHandler
├── mapper/          # Conversores entre entidades e DTOs
├── repositories/    # Repositórios Spring Data JPA
├── security/        # JWT, filtro de autenticação, UserDetails e ClientIpResolver
└── services/        # Regras de negócio, e-mail e rate limiting
```

---

## Variáveis de Ambiente

| Variável | Descrição | Padrão (`dev` / `application.properties`) |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Perfil ativo (`dev`, `prod`, `test`) | `dev` |
| `SPRING_DATASOURCE_URL` | URL JDBC do PostgreSQL | `jdbc:postgresql://localhost:5432/studyflow` (em `dev`) |
| `SPRING_DATASOURCE_USERNAME` | Usuário do banco | `postgres` (em `dev`) |
| `SPRING_DATASOURCE_PASSWORD` | Senha do banco | — |
| `JWT_SECRET` | Chave secreta para assinatura dos tokens JWT | `teste_local` (em `dev`) |
| `JWT_EXPIRATION` | Expiração do token em ms | `86400000` |
| `APP_CORS_ALLOWED_ORIGINS` | Origens permitidas no CORS | `http://localhost:3000` (em `dev`) |
| `APP_FRONTEND_URL` | URL base do frontend (usada no link de reset de senha) | — |
| `RATE_LIMIT_TRUSTED_PROXIES` | IPs/CIDRs de proxies confiáveis | `127.0.0.1,::1,0:0:0:0:0:0:0:1` |
| `MAIL_HOST` | Servidor SMTP | `smtp.gmail.com` |
| `MAIL_PORT` | Porta SMTP | `587` |
| `MAIL_USERNAME` | Usuário/e-mail SMTP | — |
| `MAIL_PASSWORD` | Senha ou App Password SMTP | — |
| `MAIL_FROM` | Remetente padrão dos e-mails | `${MAIL_USERNAME}` |

---

## Como Executar Localmente

### Pré-requisitos
- Java 17+
- PostgreSQL em execução (para o perfil `dev`)

### Rodando a aplicação
```bash
./mvnw spring-boot:run
```
No Windows (PowerShell):
```powershell
.\mvnw spring-boot:run
```

### Rodando os testes
Os testes utilizam H2 em memória com Flyway habilitado (perfil `test`):
```powershell
.\mvnw test
```

---

## Deploy

O projeto inclui [Dockerfile](Dockerfile) multi-stage (Java 17) e [render.yaml](render.yaml) configurados para deploy no Render com perfil `prod`.
