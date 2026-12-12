# 📝 CodeBlog - Plataforma Social de Blog para Programadores

[![Java](https://img.shields.io/badge/Java-21-ED8936?style=flat-square&logo=java)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?style=flat-square&logo=spring-boot)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791?style=flat-square&logo=postgresql)](https://www.postgresql.org/)
[![Redis](https://img.shields.io/badge/Redis-Cache-DC382D?style=flat-square&logo=redis)](https://redis.io/)
[![RabbitMQ](https://img.shields.io/badge/RabbitMQ-Mensageria-FF6600?style=flat-square&logo=rabbitmq)](https://www.rabbitmq.com/)
[![Elasticsearch](https://img.shields.io/badge/Elasticsearch-Busca-005571?style=flat-square&logo=elasticsearch)](https://www.elastic.co/elasticsearch)
![License](https://img.shields.io/badge/License-MIT-green?style=flat-square)

## 📋 Visão Geral

**CodeBlog** é uma API REST de blog social desenvolvida em **Java 21 com Spring Boot 4.1.1** (Spring Framework 7, Jackson 3), projetada para que programadores compartilhem conteúdo técnico, comentem posts, sigam uns aos outros e recebam notificações em tempo real.

A aplicação usa paginação, cache com Redis, processamento assíncrono com RabbitMQ, busca com Elasticsearch, notificações via SSE e autenticação com JWT próprio ou Auth0 (OTP/passwordless). A documentação da API é gerada automaticamente via OpenAPI/Swagger.

## 🎯 Funcionalidades Principais

### 👥 Gestão de Usuários
- ✅ Registro e autenticação com JWT ou Auth0 via OTP
- ✅ Atualização de foto de perfil (upload assíncrono para o Cloudinary)
- ✅ Sistema de seguimento
- ✅ Visualização de seguidores e de quem o usuário segue
- ✅ Exclusão de conta

### 📝 Posts
- ✅ Criação de posts com conteúdo textual e imagens
- ✅ Edição e exclusão de posts próprios
- ✅ Feed personalizado com balanceamento entre posts de quem você segue e de quem não segue
- ✅ Visualização de posts por usuário

### 💬 Comentários
- ✅ Adicionar comentários em posts
- ✅ Visualização de comentários paginados
- ✅ Edição e exclusão de comentários próprios

### 🔔 Notificações
- ✅ Notificação ao ganhar um novo seguidor
- ✅ Entrega em tempo real via SSE (Server-Sent Events), com suporte a várias abas/dispositivos
- ✅ Listagem de não lidas e marcação como lidas

### 🔍 Busca
- ✅ Busca de posts e usuários com Elasticsearch
- ✅ Sugestões (autocomplete)
- ✅ Indexação assíncrona via RabbitMQ e reindexação completa na inicialização

---

## 🛠️ Stack Tecnológico

### **Backend Framework**
| Tecnologia | Versão | Propósito |
|-----------|--------|---------|
| Java | 21 | Linguagem principal |
| Spring Boot | 4.1.1 | Framework principal |
| Spring Framework | 7.x | Base do Spring Boot |
| Spring Data JPA | - | ORM e persistência |
| Spring Web MVC | - | APIs RESTful e SSE |
| Jackson | 3.1.8 (`tools.jackson`) | Serialização JSON |
| Lombok | 1.18.48 | Redução de boilerplate |

### **Segurança & Autenticação**
| Tecnologia | Versão | Propósito |
|-----------|--------|---------|
| Spring Security | 7.x | Autenticação e autorização |
| JWT (JJWT) | 0.13.0 | Tokens stateless da aplicação |
| Auth0 Java JWT | 4.6.2 | Validação de tokens do Auth0 |
| OAuth2 Resource Server / Client | - | Integração com Auth0 (OTP) |

### **Banco de Dados**
| Tecnologia | Versão | Propósito |
|-----------|--------|---------|
| PostgreSQL | 16 (driver 42.7.14) | Banco principal |
| H2 | 2.5.252 | Banco em memória (testes) |
| Hibernate | - | Mapeamento ORM |

### **Cache, Mensageria & Busca**
| Tecnologia | Versão | Propósito |
|-----------|--------|---------|
| Spring Data Redis | - | Cache distribuído |
| Redis | 7 | Cache em memória |
| Spring AMQP | - | Integração com RabbitMQ |
| RabbitMQ | 3.13 | Filas assíncronas (com DLQ) |
| Spring Data Elasticsearch | - | Integração com Elasticsearch |
| Elasticsearch | 9.4.5 | Busca e sugestões |

### **Integração & APIs**
| Tecnologia | Versão | Propósito |
|-----------|--------|---------|
| Cloudinary | 2.5.0 | Upload e hospedagem de imagens |
| SpringDoc OpenAPI | 3.1.1 | Documentação automática (Swagger UI) |
| Spring Boot Actuator | - | Health checks e métricas |

### **Testing**
| Tecnologia | Versão | Propósito |
|-----------|--------|---------|
| JUnit 5 | - | Framework de testes |
| Mockito | - | Mocking de dependências |
| AssertJ | - | Assertions fluentes |
| Spring Boot Test | - | Utilitários de teste (MockMvc, slices) |
| Testcontainers | - | Redis, RabbitMQ e Elasticsearch efêmeros nos testes de integração |

---

## 🏗️ Arquitetura

### Padrão em Camadas
```
Controller (REST Endpoints)
    ↓ obtém o usuário logado (UserProvider) e delega
Facade (orquestração)
    ↓ converte DTOs em Commands via Mappers
Service (lógica de negócio, cache, publicação de eventos)
    ↓
Repository (Spring Data JPA / Elasticsearch)
    ↓
PostgreSQL · Redis · Elasticsearch
```

### Fluxos assíncronos (RabbitMQ)
Todas as filas ficam em um exchange do tipo topic (`user.events.exchange`), e cada uma tem sua DLQ. Os consumers tentam 3 vezes e, se continuarem falhando, a mensagem vai para a DLQ.

| Fluxo | Publisher → Consumer | O que faz |
|-------|----------------------|-----------|
| Upload de imagem | `CloudinaryUploadPublisher` → `CloudinaryUploadConsumer` | Envia a imagem (perfil ou post) ao Cloudinary e persiste a URL |
| Notificação de follow | `UserFollowPublisher` → `UserFollowConsumer` | Persiste a notificação e envia via SSE (`SseNotificationHub`) |
| Indexação de busca | `SearchIndexPublisher` → `SearchIndexConsumer` | Mantém os índices do Elasticsearch sincronizados |

Mais detalhes em [`docs/`](docs/).

### Estrutura de Diretórios
```
src/main/java/blog/code/codeblog/
├── command/            # Objetos imutáveis de comando (feed, post, search, user)
├── config/             # Redis, RabbitMQ, Cloudinary, CORS, Swagger
│   ├── security/       # SecurityConfiguration, SecurityFilter, handlers de auth
│   └── handlers/       # GlobalExceptionHandler
├── controller/         # REST Controllers
│   ├── AutheticationController
│   ├── UserController
│   ├── PostController
│   ├── CommentController
│   ├── NotificationController
│   ├── SearchController
│   └── CloudinaryController
├── dto/                # Data Transfer Objects
├── enums/              # AuthFlow, FlowImageFlag, SearchEntityType, ...
├── error/              # ErrorResponse
├── execptions/         # Exceções específicas do projeto
├── facade/             # Orquestração entre controller e service
├── mapper/             # Conversores entre entidades, DTOs e Commands
├── messaging/          # RabbitMQ
│   ├── consumer/
│   ├── event/
│   ├── listener/
│   └── publisher/
├── model/              # Entidades JPA (User, Post, Comment, UserFollow, Notification) e documentos de busca
├── repository/         # Repositórios JPA e Elasticsearch
├── service/            # Lógica de negócio
│   ├── integration/    # Auth0ServiceIntergration
│   ├── interfaces/
│   ├── provider/       # UserProvider
│   └── search/         # Indexação e busca
└── CodeBlogApplication

src/test/java/blog/code/codeblog/
├── config/             # Testes de handlers e segurança
├── controller/         # Testes dos controllers
├── integration/        # Testes de integração (support/ com Redis, RabbitMQ e Elasticsearch)
├── mapper/
├── messaging/
├── repository/
└── service/
```

> Alguns nomes têm typos históricos e são os nomes reais no código: `AutheticationController`, `execptions/`, `Auth0ServiceIntergration`.

---

## 🚀 Iniciando o Projeto

### Pré-requisitos
- **Java 21** ou superior
- **Docker** + Docker Compose (para PostgreSQL, Redis, RabbitMQ e Elasticsearch)
- Conta no **Cloudinary** (upload de imagens)
- Conta no **Auth0** (somente para o login via OTP)

> Não é preciso instalar o Maven: o projeto inclui o Maven Wrapper (`mvnw` no Linux/macOS, `mvnw.cmd` no Windows).

### 1️⃣ Clonar o repositório
```bash
git clone https://github.com/GuilhermeMenez/CodeBlog.git
cd CodeBlog
```

### 2️⃣ Subir a infraestrutura local
```bash
docker compose up -d
```

| Serviço | Porta no host | Observação |
|---------|---------------|------------|
| PostgreSQL | **5433** | banco `codeblog`, usuário `codeblog_user`, senha `change_me` (padrões do compose) |
| Redis | 6379 | |
| RabbitMQ | 5672 | painel em http://localhost:15672 (`guest` / `guest`) |
| Elasticsearch | 9200 | sem autenticação (apenas dev) |

As credenciais do Postgres e do RabbitMQ podem ser sobrescritas com `POSTGRES_DB`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `RABBITMQ_USER` e `RABBITMQ_PASSWORD`.

### 3️⃣ Configurar o perfil local
O perfil padrão é `local`, que lê `src/main/resources/application-local.yaml`. Esse arquivo **não é versionado** (está no `.gitignore`), então crie o seu com base neste modelo:

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: update
  datasource:
    url: jdbc:postgresql://localhost:5433/codeblog
    username: codeblog_user
    password: change_me
  data:
    redis:
      host: localhost
      port: 6379
  elasticsearch:
    uris: http://localhost:9200
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    listener:
      simple:
        default-requeue-rejected: false
        retry:
          enabled: true
          max-attempts: 3
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://SEU-TENANT.auth0.com/

api:
  security:
    token:
      secret: sua_chave_secreta_bem_longa

auth0:
  issuer-uri: https://SEU-TENANT.auth0.com/
  audience: https://codeblog.api
  client:
    id: SEU_CLIENT_ID
    secret: SEU_CLIENT_SECRET

cloudinary:
  cloud-name: SEU_CLOUD_NAME
  api-key: SUA_API_KEY
  api-secret: SEU_API_SECRET
```

> ⚠️ Nunca faça commit de credenciais reais.

### 4️⃣ Executar a aplicação

**Linux / macOS**
```bash
./mvnw spring-boot:run
```

**Windows (cmd)**
```cmd
mvnw.cmd spring-boot:run
```

**Windows (PowerShell)**
```powershell
.\mvnw.cmd spring-boot:run
```

A aplicação fica disponível em `http://localhost:8080`.

> 💡 **IntelliJ IDEA:** para abrir o terminal integrado, use `Alt + F12` ou `View → Tool Windows → Terminal`. Para usar o cmd em vez do PowerShell, clique na setinha ˅ ao lado do `+` no terminal e escolha **Command Prompt**, ou configure `cmd.exe` em `Settings → Tools → Terminal → Shell path`.

### 5️⃣ Acessar a documentação da API
- **Swagger UI**: http://localhost:8080/swagger-ui.html
- **OpenAPI JSON**: http://localhost:8080/v3/api-docs

### Comandos úteis

| Ação | Linux / macOS | Windows (cmd) |
|------|---------------|---------------|
| Rodar a aplicação | `./mvnw spring-boot:run` | `mvnw.cmd spring-boot:run` |
| Build completo | `./mvnw clean install` | `mvnw.cmd clean install` |
| Rodar todos os testes | `./mvnw test` | `mvnw.cmd test` |
| Rodar uma classe de teste | `./mvnw test -Dtest=UserServiceTest` | `mvnw.cmd test -Dtest=UserServiceTest` |
| Rodar um método/padrão | `./mvnw test -Dtest=UserServiceTest#follow*` | `mvnw.cmd test -Dtest=UserServiceTest#follow*` |
| Verificação do CI | `./mvnw -B verify` | `mvnw.cmd -B verify` |
| Subir a infraestrutura | `docker compose up -d` | `docker compose up -d` |
| Parar a infraestrutura | `docker compose down` | `docker compose down` |

### Produção (perfil `prod`)
Com `SPRING_PROFILES_ACTIVE=prod`, a configuração vem de variáveis de ambiente:

```env
DATABASE_URL=jdbc:postgresql://host:5432/codeblog
DATABASE_USERNAME=...
DATABASE_PASSWORD=...
JWT_SECRET=...
REDIS_HOST=...  REDIS_PORT=...  REDIS_USERNAME=...  REDIS_PASSWORD=...  REDIS_SSL=true
RABBITMQ_HOST=...  RABBITMQ_PORT=...  RABBITMQ_USER=...  RABBITMQ_PASSWORD=...
ELASTICSEARCH_URIS=...  ELASTICSEARCH_USERNAME=...  ELASTICSEARCH_PASSWORD=...
AUTH0_ISSUER_URI=...  AUTH0_AUDIENCE=...  AUTH0_CLIENT_ID=...  AUTH0_CLIENT_SECRET=...
CLOUDINARY_CLOUD_NAME=...  CLOUDINARY_API_KEY=...  CLOUDINARY_API_SECRET=...
PORT=8080
```

---

## 🧪 Testes

```bash
./mvnw test        # Linux / macOS
mvnw.cmd test      # Windows
```

Os testes usam o perfil `test` (`src/test/resources/application-test.yaml`), com H2 em memória e valores fictícios para Auth0, Cloudinary e JWT.

Os testes de integração precisam de Redis, RabbitMQ e Elasticsearch. Cada um é resolvido nesta ordem:

1. **Instância externa**, se você indicar uma. Use isto em máquinas sem Docker:
   ```bash
   ./mvnw test -Dredis.test.host=localhost -Dredis.test.port=6379 \
               -Drabbitmq.test.host=localhost -Drabbitmq.test.port=5672 \
               -Delasticsearch.test.uris=http://localhost:9200
   ```
   Ou, via variáveis de ambiente: `REDIS_TEST_HOST` / `REDIS_TEST_PORT`, `RABBITMQ_TEST_HOST` / `RABBITMQ_TEST_PORT` e `ELASTICSEARCH_TEST_URIS`.
   Os testes de Redis apagam apenas as chaves que eles mesmos criam (`integration:test:*` e os prefixos dos caches), nunca um `FLUSHDB`. Mesmo assim, prefira uma instância descartável.

2. **Testcontainers**, se houver Docker: os containers são criados automaticamente.

3. **Nenhum dos dois**: as classes que dependem desses serviços são **puladas** (não falham), com uma mensagem explicando como habilitá-las. O restante da suíte roda normalmente.

No CI (`.github/workflows/ci.yml`), Redis, RabbitMQ e Elasticsearch rodam como service containers e são passados aos testes por essas variáveis de ambiente.

---

## 📚 Endpoints Principais

### 🔐 Autenticação
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| POST | `/auth/register` | Registrar novo usuário |
| POST | `/auth/login` | Fazer login e obter JWT token |
| POST | `/auth/logout` | Encerrar sessão atual |
| POST | `/auth/otp/send` | Enviar OTP para autenticação passwordless |
| POST | `/auth/otp/verify` | Validar OTP recebido |

### 👤 Usuários
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| GET | `/user/me` | Obter perfil do usuário logado |
| GET | `/user/{id}` | Obter perfil de um usuário pelo ID |
| PUT | `/user/edit` | Atualizar perfil do usuário logado |
| DELETE | `/user` | Deletar conta do usuário logado |
| GET | `/user/{id}/followers` | Listar seguidores |
| GET | `/user/{id}/following` | Listar seguindo |
| POST | `/user/follow` | Seguir usuário |
| POST | `/user/unfollow` | Deixar de seguir usuário |

### 📝 Posts
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| GET | `/post/posts` | Listar todos os posts |
| GET | `/post/{id}` | Obter post específico |
| GET | `/post/users/{userId}/feed` | Feed balanceado (paginado) |
| GET | `/post/userPosts/{id}` | Posts de um usuário |
| POST | `/post/newpost` | Criar novo post |
| PUT | `/post/edit` | Atualizar post próprio |
| DELETE | `/post/{id}` | Deletar post próprio |
| GET | `/post/{id}/comments` | Listar comentários de um post |
| POST | `/post/upload` | Upload de imagem para um post |

### 💬 Comentários
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| POST | `/comment/create` | Adicionar comentário |
| PUT | `/comment/update/{id}` | Atualizar comentário |
| DELETE | `/comment/delete/{id}` | Deletar comentário |

### 🔔 Notificações
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| GET | `/notifications/stream` | Assinar notificações em tempo real (SSE, `text/event-stream`) |
| GET | `/notifications/unread` | Listar notificações não lidas |
| PATCH | `/notifications/read` | Marcar todas como lidas |

### 🔍 Busca
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| GET | `/search/posts?q=&page=0&size=10` | Buscar posts |
| GET | `/search/users?q=&page=0&size=10` | Buscar usuários |
| GET | `/search/suggest?q=&limit=5` | Sugestões de posts/usuários (mínimo de 2 caracteres) |

### 📸 Mídia
| Método | Endpoint | Descrição |
|--------|----------|-----------|
| POST | `/image/upload` | Upload de imagem |
| DELETE | `/image/delete` | Deletar imagem |

> Rotas públicas: `/auth/login`, `/auth/register`, `/auth/otp/*` e Swagger. As demais exigem o header `Authorization: Bearer <token>`.

---

## 🔒 Segurança

### Implementado
✅ **Autenticação JWT**: tokens stateless validados em cada requisição por um `SecurityFilter` próprio
✅ **Login passwordless**: OTP via Auth0
✅ **Autorização**: baseada em roles e na validação de proprietário
✅ **Validação de Entrada**: Jakarta Bean Validation
✅ **Senhas Criptografadas**: BCrypt via Spring Security
✅ **CORS**: configurado para desenvolvimento e produção
✅ **Global Exception Handler**: mensagens de erro seguras e consistentes
✅ **Proteção contra CVEs**: versões de dependências fixadas no `pom.xml`

### Versões fixadas no `pom.xml`
```text
Tomcat:              11.0.27
Jackson 3 (BOM):     3.1.8
Jackson 2 (BOM):     2.21.8
RabbitMQ AMQP client: 5.37.0
OpenTelemetry:       1.67.0
PostgreSQL driver:   42.7.14
H2:                  2.5.252
```

---

## 📊 Padrões de Resposta da API

### ✅ Sucesso (200 OK)
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "João Silva",
  "email": "joao@example.com",
  "photo": "https://cloudinary.com/...",
  "followersCount": 45,
  "followingCount": 28,
  "createdAt": "2024-03-17T10:30:00"
}
```

### 📄 Paginação (200 OK)
```json
{
  "content": [
    { "id": "...", "title": "Como usar Spring Security", "content": "..." },
    { "id": "...", "title": "JWT Best Practices", "content": "..." }
  ],
  "currentPage": 0,
  "totalPages": 5,
  "totalElements": 50,
  "size": 10,
  "first": true,
  "last": false,
  "empty": false
}
```

### ❌ Erro (4xx/5xx)
```json
{
  "timestamp": "2024-03-17T10:30:00",
  "status": 401,
  "error": "Invalid credentials",
  "message": "Invalid credentials",
  "path": "/auth/login"
}
```

> Todas as respostas de erro usam o formato `ErrorResponse` (`timestamp`, `status`, `error`, `message`, `path`). Hoje `error` e `message` trazem o mesmo texto.

### ⚠️ Validação (400 Bad Request)
```json
{
  "timestamp": "2024-03-17T10:30:00",
  "status": 400,
  "error": "Validation error in submitted data",
  "message": "Validation error in submitted data",
  "path": "/auth/register"
}
```

---

## 🔧 Técnicas Implementadas

### 1️⃣ **Feed Balanceado com Shuffle Determinístico**
- A seed vem do timestamp dividido por `feed.seed-interval-ms`, então a ordem fica estável dentro de cada janela de tempo
- O resultado fica em cache no Redis, e a chave inclui essa janela
- Limite máximo de posts buscados configurável (`feed.max-posts-fetch-limit`)
- Filtro temporal (`feed.recent-posts-days`, padrão 7 dias) para posts de quem você não segue

### 2️⃣ **Cache com Redis**
- `@Cacheable` / `@CacheEvict` com TTL próprio para cada cache (feed, posts do usuário, comentários, seguidores, ...)
- Os caches afetados são invalidados a cada mutação

### 3️⃣ **Processamento Assíncrono**
- Upload de imagens, notificações e indexação de busca rodam fora da requisição via RabbitMQ
- Retry automático (3 tentativas) e Dead Letter Queue para cada fila
- Mensagens em JSON

### 4️⃣ **Notificações em Tempo Real**
- SSE com um `SseEmitter` por aba/dispositivo (`SseNotificationHub`)
- Notificações persistidas, que também podem ser consultadas depois

### 5️⃣ **Busca Full-Text**
- Índices de posts e usuários no Elasticsearch, com settings próprios (`src/main/resources/elasticsearch/`)
- Sincronização via eventos e reindexação em lote na inicialização (`app.search.*`)

### 6️⃣ **Arquitetura em Camadas**
- Controller → Facade → (Mapper → Command) → Service → Repository
- DTOs e Commands imutáveis entre as camadas
- Global Exception Handler centralizado

### 7️⃣ **Testing**
- Testes unitários com Mockito
- Testes de controllers com MockMvc
- Testes de integração com Testcontainers (ou instâncias externas)
- CI no GitHub Actions rodando `./mvnw -B verify`

---

## 📝 Licença

Este projeto está sob a licença MIT.

---

## 👨‍💻 Autor

Desenvolvido por **Guilherme Menezes**

- 📧 Email: guilhermemenezestav@gmail.com
- 💼 LinkedIn: [Guilherme Menezes](https://www.linkedin.com/in/guilherme-menezes-tavares/)
- 🐙 GitHub: [GuilhermeMenez](https://github.com/GuilhermeMenez)

---

## 📞 Suporte

Para dúvidas ou problemas, abra uma issue no repositório ou entre em contato pelo email.

---

## 🎓 Aprendizados e Melhorias Futuras

### ✨ Próximas Features
- [x] Sistema de notificações
- [x] Busca avançada com Elasticsearch
- [ ] Uso de IA para auxiliar na criação dos posts

### 🔍 Melhorias de Infraestrutura
- [x] Uso de Docker (docker compose para o ambiente local)
- [ ] Serviço de monitoramento (ex: New Relic, Datadog)
- [ ] Serviço de logging (ex: Kibana, OpenSearch)

### 🛡️ Melhorias de Segurança
- [ ] 2FA (Two-Factor Authentication)
- [ ] RBAC (Role-Based Access Control)

---

*Última atualização: Novembro 2026*
