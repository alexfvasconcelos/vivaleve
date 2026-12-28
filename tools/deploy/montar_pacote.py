"""Uso: python -I tools/deploy/montar_pacote.py <raiz do projeto>
Monta o pacote de implantação (homologação com Asaas sandbox) em <raiz>/deploy/vivaleve-deploy.zip.
Gera segredos novos (banco, criptografia, bootstrap, webhook) direto nos arquivos; nada é impresso."""
import base64, hashlib, io, os, secrets, shutil, sys, zipfile

RAIZ = sys.argv[1]
ORIGEM = os.path.join(os.path.dirname(os.path.abspath(__file__)), "modelos")
SAIDA = os.path.join(RAIZ, "deploy")


def ler_env(caminho):
    valores = {}
    for linha in io.open(caminho, encoding="utf-8"):
        linha = linha.rstrip("\r\n")
        if "=" in linha and not linha.lstrip().startswith("#"):
            k, v = linha.split("=", 1)
            valores[k.strip()] = v.strip().strip('"')
    return valores


env_local = ler_env(os.path.join(RAIZ, ".env"))
senha_banco = secrets.token_urlsafe(24)
token_bootstrap = secrets.token_urlsafe(32)
segredos = {
    "__DB_PASSWORD__": senha_banco,
    "__CRYPTO_KEY__": base64.b64encode(secrets.token_bytes(32)).decode(),
    "__BOOTSTRAP_HASH__": hashlib.sha256(token_bootstrap.encode()).hexdigest(),
    "__BOOTSTRAP_TOKEN__": token_bootstrap,
    "__WEBHOOK_TOKEN__": secrets.token_urlsafe(32),
    "__ASAAS_API_URL__": env_local.get("ASAAS_API_URL", "https://api-sandbox.asaas.com/v3"),
    "__ASAAS_API_KEY__": env_local["ASAAS_API_KEY"],
}
if "sandbox" not in segredos["__ASAAS_API_URL__"]:
    sys.exit("ASAAS_API_URL do .env nao e o sandbox; pacote nao gerado")

os.makedirs(SAIDA, exist_ok=True)
destino_zip = os.path.join(SAIDA, "vivaleve-deploy.zip")
with zipfile.ZipFile(destino_zip, "w", zipfile.ZIP_DEFLATED) as z:
    # Modelos de configuração e scripts, com os segredos aplicados
    for base, _, arquivos in os.walk(ORIGEM):
        for nome in arquivos:
            caminho = os.path.join(base, nome)
            relativo = os.path.relpath(caminho, ORIGEM).replace(os.sep, "/")
            texto = io.open(caminho, encoding="utf-8").read()
            for chave, valor in segredos.items():
                texto = texto.replace(chave, valor)
            info = zipfile.ZipInfo("vivaleve/" + relativo)
            info.external_attr = (0o750 if nome.endswith(".sh") else 0o640) << 16
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, texto.replace("\r\n", "\n"))
    z.write(os.path.join(RAIZ, "api", "target", "vivaleve-api-0.1.0.jar"), "vivaleve/api/vivaleve-api.jar")
    for app in ("app", "painel"):
        dist = os.path.join(RAIZ, "apps", app, "dist")
        for base, _, arquivos in os.walk(dist):
            for nome in arquivos:
                caminho = os.path.join(base, nome)
                z.write(caminho, "vivaleve/web/" + app + "/" + os.path.relpath(caminho, dist).replace(os.sep, "/"))
print("pacote gerado:", destino_zip, os.path.getsize(destino_zip) // 1024, "KB")
