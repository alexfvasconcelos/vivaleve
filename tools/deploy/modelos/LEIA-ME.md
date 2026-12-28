# Vivaleve: instalação no servidor (homologação com Asaas sandbox)

> **Este pacote contém segredos:** a senha do banco, a chave de criptografia, a chave do Asaas sandbox e o token do primeiro administrador.
> Não envie por e-mail nem por WhatsApp. Leve por SCP ou SFTP e apague o zip do seu computador depois de instalar.

## O que é preciso

- Uma VPS com Ubuntu 22.04 ou 24.04, ou Debian 12, com pelo menos 2 GB de RAM e acesso root por SSH.
- Dois endereços apontando, com registro **A** no DNS, para o IP da VPS. Por exemplo:
  - `app.seudominio.com.br`: o quiz, a compra e a área do assinante;
  - `painel.seudominio.com.br`: o painel da equipe.

## Instalação

```bash
# no seu computador
scp vivaleve-deploy.zip root@IP_DO_SERVIDOR:/root/

# no servidor
cd /root && unzip vivaleve-deploy.zip && cd vivaleve
sudo ./scripts/instalar.sh app.seudominio.com.br painel.seudominio.com.br seu-email@seudominio.com.br
```

O script faz, nesta ordem:
1. instala Java 21, MariaDB, nginx e certbot;
2. cria o usuário de sistema `vivaleve`;
3. cria o banco;
4. emite os certificados HTTPS;
5. configura o nginx e o serviço `vivaleve-api`;
6. programa o backup diário (03:30);
7. libera no firewall só SSH, HTTP e HTTPS.

Na primeira subida, a API cria as tabelas e carrega a TACO. Isso leva cerca de 1 minuto.

## Primeiro acesso (administrador)

```bash
./scripts/criar_admin.sh painel.seudominio.com.br
```

O script pede o e-mail, o nome e a senha. Depois:
1. Entre em `https://painel.seudominio.com.br`.
2. Configure a verificação em duas etapas com o Google Authenticator ou o Microsoft Authenticator.
3. **Anote os códigos de recuperação.**

O script funciona **uma única vez**. Os próximos membros entram pela tela **Equipe**, por convite.

## Asaas sandbox: webhook

No Asaas sandbox, vá em **Integrações → Webhooks** e cadastre:
- **URL:** `https://app.seudominio.com.br/webhooks/asaas`
- **Token de autenticação:** `__WEBHOOK_TOKEN__`
- **Eventos:** cobranças (pagamento confirmado, recebido, estornado etc.)

## Como está configurado (perfil `hml`)

| Item | Situação |
|---|---|
| Pagamento | **Asaas sandbox**: cobranças de teste, sem dinheiro real |
| Pagamento simulado e link de ativação na tela | **Desligados**, porque a API não sobe com eles ligados em hml ou prod |
| Envio de e-mail | **Ainda não implantado**: o comprador não recebe o link para criar a senha |
| Plano alimentar | **Bloqueado** até a validação das regras por nutricionista (`VIVALEVE_PLANO_REGRASVALIDADAS=false`) |
| Painel | Verificação em duas etapas obrigatória |

## Operação

| Ação | Comando |
|---|---|
| Ver se está no ar | `systemctl status vivaleve-api` |
| Ver o log | `journalctl -u vivaleve-api -n 200` |
| Testar a saúde da API | `curl http://127.0.0.1:8091/actuator/health` |
| Fazer backup agora | `sudo /opt/vivaleve/backup.sh` (os arquivos ficam em `/opt/vivaleve/backup`) |
| Restaurar | `gunzip -c ARQUIVO.sql.gz \| mariadb vivaleve` |
| Atualizar com um pacote novo | `sudo /opt/vivaleve/atualizar.sh /root/vivaleve-deploy.zip` (faz backup antes) |
| Configuração e segredos | `/etc/vivaleve/vivaleve.env` (depois de editar: `systemctl restart vivaleve-api`) |

**Importante:** guarde uma cópia offline do `/etc/vivaleve/vivaleve.env`. Sem a `VIVALEVE_CRYPTO_KEY`, os dados de saúde do banco **não podem ser lidos**, nem a partir de um backup.

## Para ir à produção (vendas reais)

1. Implantar o envio de e-mail, com domínio próprio e SPF/DKIM.
2. Validar as regras e as receitas com nutricionista e então mudar para `VIVALEVE_PLANO_REGRASVALIDADAS=true`.
3. Publicar os textos jurídicos revisados: consentimento de saúde, termos e privacidade.
4. Fazer as trocas no `vivaleve.env`:
   - `SPRING_PROFILES_ACTIVE=prod`;
   - `ASAAS_API_URL=https://api.asaas.com/v3`;
   - a chave de produção do Asaas;
   - um token de webhook novo.
5. Fazer uma compra real de ponta a ponta antes de abrir a campanha.
