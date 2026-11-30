# Assinatura Android e atualização

## Por que a mesma chave é necessária

O Android só instala uma atualização por cima quando o APK novo é assinado por um certificado compatível com o aplicativo instalado. O nome do arquivo, o versionName ou o fato de habilitar V1/V2/V3/V4 não substituem essa exigência.

Se você já tem um APK antigo do mesmo aplicativo instalado, não desinstale antes de verificar o certificado dele. A chave privada original é necessária para continuar a mesma identidade. Não existe maneira de extrair a chave privada do APK.

Como o repositório DVD-Screen estava praticamente vazio e não continha um keystore, a configuração deste projeto começa sem uma identidade de assinatura anterior.

O APK de depuração distribuído nos artefatos é assinado por uma chave efêmera do runner, que deixa de existir no fim da execução. Nenhuma chave nova instala por cima dele: desinstale o aplicativo de depuração uma única vez antes de instalar o APK de lançamento.

## Segredos do GitHub Actions

Guarde o keystore fora do repositório e adicione estes quatro segredos em Settings → Secrets and variables → Actions:

| Nome | Valor |
| --- | --- |
| ANDROID_KEYSTORE_BASE64 | Conteúdo Base64 do arquivo .jks |
| ANDROID_KEYSTORE_PASSWORD | Senha do keystore |
| ANDROID_KEY_ALIAS | Alias da chave |
| ANDROID_KEY_PASSWORD | Senha da chave |

Linux:

    base64 -w 0 dvd-screen-release.jks

macOS:

    base64 < dvd-screen-release.jks | tr -d '\n'

PowerShell:

    [Convert]::ToBase64String([IO.File]::ReadAllBytes(".\dvd-screen-release.jks"))

Não cole o keystore, a senha ou o Base64 em issues, commits, README ou mensagens públicas.

## Criar a chave de atualização pelo GitHub (sem computador)

O workflow `Create update signing key` gera a chave sem precisar de um computador:

1. Abra Actions → Create update signing key → Run workflow.
2. Digite uma senha forte (mínimo 8 caracteres) e execute. A mesma senha protege o keystore e o pacote baixado; escolha uma senha exclusiva deste projeto.
3. Baixe o artefato `DVD-Screen-signing-key-*`, que expira em 1 dia. Ele contém o keystore `.jks`, o keystore em Base64 e as instruções.
4. Siga as instruções do pacote: copie o Base64, cadastre os quatro segredos ANDROID_* e reexecute o Build Android APK.
5. Depois de conferir que a release `android-latest` foi publicada com o APK assinado, apague o artefato da execução da chave para que ela não permaneça disponível no GitHub.

## Esquemas de assinatura

O workflow usa apksigner com:

- V1: compatibilidade baseada em JAR.
- V2: bloco de assinatura integral do APK.
- V3: metadados de assinatura e suporte à rotação de chaves.
- V4: assinatura compatível com instalação incremental, emitida no arquivo lateral .apk.idsig.

V4 não é uma quinta chave nem fica embutida no APK; depende de uma assinatura V2 ou V3 e é entregue em arquivo separado. Para instalação normal do APK, mantenha o APK assinado; o .idsig é usado nos fluxos compatíveis com instalação incremental.

## Atualizações futuras

Mantenha o mesmo keystore, alias e senhas em todas as execuções. O workflow usa github.run_number como versionCode, de modo que os builds de execuções posteriores avancem a versão. Um APK de depuração não é compatível com a identidade do APK de lançamento.
