# COMANDOS — DESENVOLVIMENTO WINDOWS E PUBLICAÇÃO LINUX

**Este arquivo é operacional. Não altera requisitos nem decisões arquiteturais.**  
Os comandos abaixo são modelos: a IA deve confirmar caminhos, nomes de módulos e scripts reais do repositório antes de executá-los.

## 1. Pré-requisitos Windows

- JDK 21;
- Node.js LTS compatível com o projeto;
- pnpm na versão fixada;
- MariaDB instalado como serviço Windows;
- (sem Redis: sessões no MariaDB);
- Git.

Verificar:
```powershell
java -version
node --version
pnpm --version
git --version
```

Verificar serviços (o nome varia conforme a instalação):
```powershell
Get-Service *MariaDB*
```

Não instalar nem reiniciar serviços sem autorização.

## 2. Banco MariaDB

Conectar usando cliente MariaDB/MySQL e credencial administrativa local. Não colocar senha em linha de comando, histórico ou relatório.

Criar banco e usuário de aplicação com privilégio mínimo. Os nomes e scripts definitivos devem ser documentados pela implementação.

Configuração via `.env` local, nunca versionar:
```dotenv
SPRING_PROFILES_ACTIVE=dev
SERVER_PORT=8091
DB_HOST=localhost
DB_PORT=3306
DB_NAME=vivaleve_dev
DB_USERNAME=vivaleve_app
DB_PASSWORD=
```

## 3. Backend

Na pasta real do backend:
```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Se o Maven Wrapper ainda não existir, a IA deve criá-lo e documentar a versão.

## 4. Frontend

Na raiz do workspace (`pnpm` não está no PATH; usar `corepack pnpm`):
```powershell
corepack pnpm install
corepack pnpm --filter @vivaleve/app dev
corepack pnpm --filter @vivaleve/painel dev
```

Os nomes dos filtros correspondem aos `package.json` reais. Não inventar scripts.

Build:
```powershell
corepack pnpm -r build
```

## 5. Testes

Backend:
```powershell
.\mvnw.cmd test
```

Frontend:
```powershell
pnpm -r test
pnpm -r build
```

Executar somente scripts que existam. Documentar os comandos reais após a implementação.

## 6. Migrations e banco

As migrations devem ser aplicadas pelo Flyway configurado na aplicação/build. Antes de executar migration em banco com dados, verificar ambiente, fazer backup e confirmar autorização.

Nunca executar limpeza/reset no banco de desenvolvimento do usuário sem autorização explícita.

## 7. Git

```powershell
git status
git switch -c feat/nome-da-tarefa
git add .
git commit -m "feat: descricao objetiva"
git push -u origin feat/nome-da-tarefa
```

Não incluir `.env`, segredos, dumps de banco, uploads privados ou dados pessoais no Git.

## 8. Backup local

O procedimento de backup deve ser testado e documentado com:
- nome do banco;
- ferramenta/versão;
- destino protegido;
- retenção;
- teste de restauração.

Não considerar backup válido sem testar restauração.

## 9. Publicação futura Linux — somente com autorização

Estratégia prevista, sem Docker:
- build JAR no CI/ambiente aprovado;
- build estático dos frontends;
- cópia de artefatos por canal seguro;
- serviço systemd sob usuário sem privilégios;
- Nginx;
- MariaDB no servidor;
- TLS;
- backup antes de migrations;
- smoke tests e rollback.

Os comandos definitivos dependem da distribuição Linux, usuário, domínio, diretórios e provedor. Não executar comandos remotos até esses dados serem confirmados.

## 10. Proibição explícita

Não executar nem criar:
- `docker`;
- `docker compose`;
- `docker build`;
- `Dockerfile`;
- `compose.yaml`;
- Testcontainers;
- publicação de imagem de container.

## 11. Comandos reais validados na Etapa 01

Backend (JDK 21 explícito porque o PATH aponta para JDK 25):
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot"
.\mvnw.cmd -batch-mode clean test package
```

Frontends (raiz do workspace):
```powershell
corepack pnpm install
corepack pnpm -r typecheck
corepack pnpm -r test
corepack pnpm -r build
```

Banco local MariaDB/XAMPP em `3307`, usuário `root` sem senha (sem expor senha em linha de comando; valores sensíveis ficam somente em `.env`):
```powershell
Get-Content -LiteralPath "api\src\main\resources\db\migration\V1__identidade_fundacao.sql" -Raw -Encoding UTF8 |
  & "C:\xampp\mysql\bin\mysql.exe" -h 127.0.0.1 -P 3307 -u root vivaleve
```

Inicialização local para validar Flyway + `ddl-auto: validate` + fail-closed do banco (substituir `<BASE64_32_BYTES>` por chave de desenvolvimento; nunca usar chave fixa em produção):
```powershell
$envFile = ".env"
Get-Content -LiteralPath $envFile -Encoding UTF8 | ForEach-Object {
  if ($_ -match '^([A-Z0-9_]+)=(.*)$') {
    $nome = $Matches[1]; $valor = $Matches[2].TrimEnd("`r")
    Set-Item -Path "env:$nome" -Value $valor
  }
}
$env:DB_URL = 'jdbc:mariadb://127.0.0.1:3307/vivaleve?useUnicode=true&characterEncoding=utf8mb4&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&serverTimezone=UTC'
$env:VIVALEVE_CRYPTO_KEY = '<BASE64_32_BYTES>'
& "C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot\bin\java.exe" `
  -Dspring.datasource.username=root `
  -jar "api\target\vivaleve-api-0.1.0.jar"
```

Verificação do fail-closed (com o MariaDB parado):
```powershell
curl.exe -s -i http://127.0.0.1:8091/app/auth/csrf
```

## 11. Cookies em desenvolvimento

Em HTTP local, o `.env` define `COOKIE_APP=VivaApp` e `COOKIE_PAINEL=VivaPainel` (o prefixo `__Host-` exige `Secure`/HTTPS e é recusado pelo navegador). Em homologação e produção, não definir essas variáveis: valem os padrões `__Host-VivaApp`/`__Host-VivaPainel`, com `SECURE_COOKIE=true`.

## 12. HTTPS local

Certificado autoassinado em `.certs/` (fora do Git), válido para `localhost`, `127.0.0.1` e `::1`:
```powershell
$env:VITALEVE_TLS_CERT = "I:\DataLakerSistemas\Vivaleve\.certs\localhost.pem"
$env:VITALEVE_TLS_KEY  = "I:\DataLakerSistemas\Vivaleve\.certs\localhost-key.pem"
corepack pnpm --filter app dev
```
O navegador mostra aviso de certificado não confiável até o certificado ser importado em "Autoridades de Certificação Raiz Confiáveis" do usuário.

## 13. 2FA do painel em desenvolvimento

`VIVALEVE_EXIGIR_2FA_PAINEL=false` no `.env` desativa temporariamente o 2FA do painel (CHG-008, pendente). Para reativar, remover a linha e reiniciar a API. Em `prod`/`hml` o valor `false` impede a inicialização.

## 14. Pagamento simulado (somente desenvolvimento)

`VIVALEVE_PAGAMENTO_SIMULADO=true` no `.env` dispensa o Asaas: o checkout cria cobranças fictícias e a tela de espera mostra "Simular pagamento confirmado". Para usar o sandbox real, trocar para `false`, colocar uma `ASAAS_API_KEY` válida e reiniciar a API. Em `prod`/`hml` o valor `true` impede a inicialização.

## 15. Base TACO

Para regenerar a migração a partir da planilha oficial (baixar de https://www.nepa.unicamp.br/arquivo/uploads/taco-4a-edicao/taco-4a-edicao-2/ para uma pasta própria):
```powershell
python -I tools	aco\gerar_seed_taco.py <caminho	aco4.xlsx> api\src\mainesources\db\migration\V7__base_taco_4ed.sql
```
A V7 já aplicada não deve ser alterada: uma nova edição da TACO entra como nova migração e nova linha em `fonte_nutricional`.
