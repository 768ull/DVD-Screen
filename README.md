# DVD Screen And Much More

Aplicativo Android nativo que reproduz o protetor de tela clássico do logotipo DVD Video.

## O que está implementado

- Interface 100% nativa em Java/Android (View, Canvas e VectorDrawable), sem WebView, navegador ou conteúdo remoto.
- Orientação horizontal (paisagem fixa), tela cheia imersiva e tela mantida ligada durante a animação.
- Animação bloqueada durante a abertura: o logotipo fica parado na posição inicial enquanto o Android abre a tela; o movimento só é liberado automaticamente após 1,6 segundo, quando a Activity tem foco e o layout permanece estável por oito quadros. Ao sair do app, a animação pausa; ao retornar, repete a espera.
- Fundo preto; o logotipo DVD quica nas quatro bordas e muda para uma cor viva aleatória ao colidir.
- Movimento na velocidade clássica aproximada de 125 dp/s, baseada nos 2 pixels por intervalo de 16 ms do simulador original, com passos fixos de 1/120 s; atrasos longos são descartados em vez de virarem saltos ou acelerações. A animação não consome quadros enquanto está bloqueada.
- Logo vetorial incluído dentro do APK. O app funciona offline.
- Botão circular com a letra **V** no canto superior direito, desenhado pela própria interface do DVD Screen com Canvas (flutuante sobre a animação, sem o estilo padrão do Android); a animação ocupa a tela inteira. O botão abre um painel de seleção também desenhado pelo aplicativo, com três skins: DVD Video, DVD Clássico (sem VIDEO, com disco e furo central) e DVD Video (Alt, com VIDEO separado abaixo do disco). Não usa o widget Button nem o AlertDialog do sistema. A escolha é salva no aparelho.

## Referências usadas

A lógica de colisão e mudança de cor foi portada das implementações deste proprietário:

- [DVD-Screensaver-Simulator](https://github.com/768ull/DVD-Screensaver-Simulator) — movimento por eixos, inversão de direção e mudança de cor nas colisões.
- [dvd-screensaver](https://github.com/768ull/dvd-screensaver) — fundo preto, logotipo vetorial DVD e cores aleatórias após mudar de direção.

O segundo repositório declara licença MIT. O aviso de copyright e a licença foram preservados em THIRD_PARTY_NOTICES.md.

## Construção

O workflow Build Android APK compila o projeto automaticamente em cada envio para main e também pode ser iniciado manualmente em Actions.

- O artefato DVD-Screen-debug-* é apenas para teste. Ele usa a chave de depuração efêmera do runner e não deve ser usado como base de atualizações.
- O artefato DVD-Screen-release-* é produzido quando os quatro segredos de assinatura abaixo estão configurados. Ele contém o APK assinado e o arquivo separado .idsig da assinatura V4.

## Assinatura e atualizações

Para instalar uma atualização por cima de um APK existente, o Android exige que o novo APK tenha o mesmo certificado de assinatura do APK instalado. A chave privada não pode ser recuperada de um APK já assinado. Como este repositório começou sem código ou keystore, uma chave nova criada para este projeto passa a ser a identidade de assinatura das versões futuras, mas não substitui a chave de outro APK já instalado.

Configure estes segredos em Settings → Secrets and variables → Actions:

- ANDROID_KEYSTORE_BASE64: keystore .jks codificado em Base64.
- ANDROID_KEYSTORE_PASSWORD: senha do keystore.
- ANDROID_KEY_ALIAS: alias da chave.
- ANDROID_KEY_PASSWORD: senha da chave.

Nunca envie o keystore nem suas senhas ao repositório público. Guarde uma cópia offline e use sempre a mesma chave nas próximas versões. O workflow ativa V1, V2, V3 e V4; V4 é entregue separadamente como DVD-Screen-release.apk.idsig.

Para criar a chave de atualização sem usar um computador, execute o workflow Create update signing key em Actions e siga as instruções do artefato gerado. Consulte docs/SIGNING.md para instruções de configuração e limitações de atualização.

## Arquivo .scr enviado para análise

O arquivo anexado foi identificado como um executável PE32+ x86-64 do Windows, com subsistema de console e sem diretório de recursos do PE. Ele não é uma imagem de logotipo nem um recurso Android e não foi executado nem embutido no APK. A animação Android usa o vetor local do projeto dvd-screensaver.

## Requisitos

- Android 6.0 (API 23) ou superior.
- Java 17 e Android SDK Platform 35 para compilar.

## Ícone do aplicativo

O ícone foi ajustado para usar um desenho vetorial azul (#168BFF) sobre fundo preto, com margens de segurança para evitar cortes nos formatos quadrado, circular e adaptativo do Android. O texto DVD VIDEO também usa o azul. O nome “DVD Screen” exibido pelo launcher ao lado/abaixo do ícone continua sendo renderizado pelo próprio Android e segue a cor do tema do sistema.


## Módulos de animação

O aplicativo possui três módulos nativos selecionáveis em Configurações → Módulos:

- **Padrão:** mantém a animação original do DVD Screen.
- **MiSTer DVD:** reimplementa para Android o comportamento documentado da tela de descanso do MiSTer DVD: logo monocromática de um bit, paleta de oito cores por colisão, pequenas variações de velocidade e clarão branco quando os dois eixos atingem uma quina no mesmo passo.
- **DVD Engine:** motor nativo Java/Android com passos fixos, colisões, restituição, gravidade, flutuação e interação por toque.

A escolha do módulo é salva no aparelho. O APK não inclui FPGA, Quartus, player MPEG-2, decodificadores ou bibliotecas de reprodução do MiSTer; somente a lógica visual de idle logo foi reimplementada para Android.


## Catálogo de Variáveis

O botão **Variáveis** agora abre categorias para Google, Microsoft, PlayStation, Nintendo, SEGA, Blu-ray e DVD/CD. Os itens ficam em um catálogo Java local, com rolagem dentro de cada categoria e seleção persistida no aparelho. A seleção altera a logo animada sem substituir o módulo de movimento escolhido.

- Google: retrato local de 199 nomes únicos entre 200 listagens públicas de apps Google LLC consultadas em novembro de 2026; um título repetido foi consolidado. Nomes, versões, disponibilidade e presença regional podem mudar.
- Microsoft: apps móveis publicados na Play Store e produtos Windows, incluindo Windows, Windows App e Xbox.
- Os símbolos são desenhos vetoriais simplificados, feitos pelo Canvas do aplicativo para identificação visual. Não são arquivos oficiais das empresas e não indicam parceria, certificação ou endosso.
- O identificador Android `com.dvd.screen` e as preferências anteriores foram preservados para compatibilidade de instalação e configurações existentes.

O catálogo fica embutido no APK, funciona offline e pode receber novos itens sem alterar a estrutura da interface.
