# Inventory API

API REST multi-tenant para gestão de categorias, produtos e movimentações de estoque. Cada tenant utiliza um schema PostgreSQL independente.

## Stack

- Java 21 e Spring Boot 4
- Spring Data JPA/Hibernate 7
- PostgreSQL 16 e Flyway
- Spring Security + JWT
- springdoc OpenAPI/Swagger
- JUnit 5, Mockito e Testcontainers
- Docker e GitHub Actions

## Arquitetura

```text
Cliente
  -> X-Tenant-ID + Authorization
  -> TenantFilter valida tenant e define o schema
  -> JwtAuthenticationFilter valida token e perfil
  -> Controller -> Service -> Repository -> Entity
  -> SchemaMultiTenantConnectionProvider aplica o search_path/schema
```

O fluxo usa `TenantContext` para transportar o schema durante a requisição. A conexão é devolvida ao pool com o schema restaurado para `public`, e o contexto é limpo no `finally`.

## Decisões

| Decisão | Motivo | Alternativa |
|---|---|---|
| Schema por tenant | Isolamento forte com baixo custo | Banco separado ou coluna tenant_id |
| UUID | IDs não enumeráveis | Long/BIGSERIAL |
| Flyway programático | Migrations em schemas criados em runtime | Flyway automático |
| DTOs como Records | Objetos de transporte imutáveis | Lombok/classes mutáveis |
| Soft delete | Preserva histórico de estoque | Delete físico |
| Lock pessimista no estoque | Evita venda simultânea sem estoque | Lock otimista |

## Executar

Configure um banco PostgreSQL via variáveis:

```powershell
$env:DB_URL="jdbc:postgresql://host:5432/neondb?sslmode=require"
$env:DB_USER="usuario"
$env:DB_PASSWORD="senha"
$env:JWT_SECRET="uma-chave-com-pelo-menos-32-bytes"
$env:PLATFORM_ADMIN_EMAIL="admin@exemplo.com"
$env:PLATFORM_ADMIN_PASSWORD="senha-forte-com-12-caracteres-ou-mais"
$env:CORS_ORIGINS="http://localhost:3000"
$env:SPRING_PROFILES_ACTIVE="dev"
.\mvnw.cmd spring-boot:run
```

Swagger: `http://localhost:8080/swagger-ui/index.html`

Health: `http://localhost:8080/actuator/health`

## Variáveis

| Variável | Obrigatória | Uso |
|---|---|---|
| DB_URL | Sim | JDBC do PostgreSQL direto |
| DB_USER | Sim | Usuário |
| DB_PASSWORD | Sim | Senha |
| JWT_SECRET | Sim | Chave JWT com 32+ bytes |
| CORS_ORIGINS | Não | Origens separadas por vírgula |
| PLATFORM_ADMIN_EMAIL | Recomendado no primeiro deploy | Cria o primeiro admin da plataforma se a tabela estiver vazia |
| PLATFORM_ADMIN_PASSWORD | Recomendado no primeiro deploy | Senha inicial (12–72 bytes UTF-8); remova após bootstrap |
| SPRING_PROFILES_ACTIVE | Não | Use `prod` no ambiente de deploy |

O primeiro login administrativo é `POST /api/auth/platform/login` sem `X-Tenant-ID`. O administrador cria tenants em `POST /api/tenants` e provisiona o primeiro `TENANT_ADMIN` por `POST /api/tenants/{slug}/users`. Os demais usuários são geridos por `TENANT_ADMIN` em `/api/users`.

## Docker

```powershell
docker build -t inventory-api .
docker run -p 8080:8080 --env-file .env inventory-api
```

## Deploy no Render

O deploy público não é executado automaticamente por este repositório: requer uma conta e um banco PostgreSQL configurados no provedor. O Dockerfile e o health check já estão prontos.

1. **Prepare o banco:** crie um PostgreSQL no Neon (ou serviço compatível) e copie a conexão direta, não a URL do pooler. A URL deve começar com `jdbc:postgresql://` e incluir `sslmode=require` quando exigido pelo provedor.
2. **Prepare as credenciais:** gere um segredo JWT aleatório de pelo menos 32 bytes. No PowerShell:

   ```powershell
   $bytes = New-Object byte[] 48
   $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $rng.GetBytes($bytes)
   [Convert]::ToBase64String($bytes)
   $rng.Dispose()
   ```

   Guarde o resultado em um gerenciador de segredos. Não o adicione ao Git nem ao README.
3. **Crie o serviço web:** no Render, conecte o repositório GitHub e escolha **Docker** como runtime. Aponte o serviço para a branch `main`; mantenha o Dockerfile na raiz e informe a porta `8080`. Configure `/actuator/health` como health check.
4. **Configure as variáveis do serviço:** `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ORIGINS` e `SPRING_PROFILES_ACTIVE=prod`. Para o primeiro deploy, configure também `PLATFORM_ADMIN_EMAIL` e `PLATFORM_ADMIN_PASSWORD` (12–72 bytes UTF-8).
5. **Valide o primeiro deploy:** aguarde o workflow de CI ficar verde e o serviço ficar healthy. Confirme `https://<host-do-servico>/actuator/health`; a resposta deve conter `"status":"UP"`. As migrations públicas são executadas na inicialização.
6. **Crie o tenant e seu administrador:** faça login em `/api/auth/platform/login`, use o JWT para criar um tenant em `/api/tenants` e depois crie o primeiro usuário tenant em `/api/tenants/{slug}/users` com role `TENANT_ADMIN`. Em seguida, faça login em `/api/auth/login` enviando `X-Tenant-ID: <slug>`.
7. **Finalize a configuração:** remova `PLATFORM_ADMIN_PASSWORD` das variáveis do provedor após confirmar que o admin foi criado. Atualize `CORS_ORIGINS` com as origens HTTPS dos frontends e reinicie/redeploy. Valide Swagger, login, listagem de categorias/produtos e health check.

O CI em GitHub Actions executa `mvn verify` em push e pull request; o runner tem Docker para Testcontainers. Configure o provedor para deploy apenas após o CI estar verde (ou faça o deploy manual depois da aprovação do workflow). Não publique `.env` nem credenciais em logs. No plano gratuito do Neon, o primeiro acesso após inatividade pode demorar por causa do cold start.

### Fluxo de bootstrap por HTTP (PowerShell)

Depois de copiar os valores secretos para variáveis locais seguras e o serviço estar no ar:

```powershell
$base = "https://<host-do-servico>"
$platform = Invoke-RestMethod "$base/api/auth/platform/login" -Method Post `
  -ContentType "application/json" `
  -Body (@{ email = $env:PLATFORM_ADMIN_EMAIL; password = $env:PLATFORM_ADMIN_PASSWORD } | ConvertTo-Json)
$headers = @{ Authorization = "Bearer $($platform.token)" }
$tenant = Invoke-RestMethod "$base/api/tenants" -Method Post -Headers $headers `
  -ContentType "application/json" `
  -Body (@{ name = "Loja"; slug = "loja-tio" } | ConvertTo-Json)
Invoke-RestMethod "$base/api/tenants/$($tenant.slug)/users" -Method Post -Headers $headers `
  -ContentType "application/json" `
  -Body (@{ email = "admin@loja.com"; password = "<senha-forte>"; role = "TENANT_ADMIN" } | ConvertTo-Json)
$tenantPassword = "<senha-forte-definida-para-o-tenant>"
$tenantLogin = Invoke-RestMethod "$base/api/auth/login" -Method Post `
  -Headers @{ "X-Tenant-ID" = $tenant.slug } `
  -ContentType "application/json" `
  -Body (@{ email = "admin@loja.com"; password = $tenantPassword } | ConvertTo-Json)
$tenantHeaders = @{
  Authorization = "Bearer $($tenantLogin.token)"
  "X-Tenant-ID" = $tenant.slug
}
Invoke-RestMethod "$base/api/products" -Method Get -Headers $tenantHeaders
```

Após o bootstrap, remova as variáveis que continham a senha do terminal e do provedor.

## Testes

```powershell
.\mvnw.cmd verify
```

Os testes unitários cobrem serviços e regras de estoque. Os testes de integração usam PostgreSQL 16 via Testcontainers e verificam login, autorização por role, isolamento entre tenants, migrations, erros HTTP, fluxo de estoque e saídas simultâneas.

## Limitações conhecidas

- A limpeza automática de schemas órfãos ainda não está implementada.
- O cache de lookup de tenants no filtro ainda não está implementado.
- O plano gratuito do Neon pode suspender o banco por inatividade; a primeira request após a suspensão pode demorar.
- Refresh token e logout estão fora do escopo atual.
- Os frontends e o deploy público ainda precisam ser criados/executados; este README fornece o roteiro operacional do deploy.
