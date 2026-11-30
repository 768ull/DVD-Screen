# DVD Screen — versão nativa para PlayStation 3

Este diretório contém uma implementação própria para PS3. Não é o APK Android convertido: o executável é compilado para a CPU **Cell/PPU** usando PSL1GHT e SDL2 compilada para PPU.

## O que está implementado

- Tela cheia com fundo preto e logotipo DVD em movimento.
- Movimento com passo fixo de 1/120 s, velocidade inicial clássica de 125 px/s e reflexão nas quatro bordas.
- A cor do logotipo muda ao colidir com uma borda.
- Botão visual **VARIAVEIS** desenhado pelo próprio aplicativo.
- Três aparências: DVD Video, DVD clássico e DVD Video Alt.
- Controle: **X** abre/aplica, **O** fecha, direcional para cima/baixo troca a opção e **START** abre/fecha o painel. Teclado também funciona para testes em host compatível.
- Logo carregado de BMP interno ao pacote; não depende de navegador, rede ou WebView durante a execução.

## Compilação

O workflow \`.github/workflows/build-ps3.yml\` instala PS3DEV/PSL1GHT, compila o SDL2 para PPU e executa os testes de movimento antes do build.

Localmente, com o ambiente PSL1GHT configurado:

\`\`\`sh
make -C ps3 test audit
make -C ps3 pkg
\`\`\`

A compilação gera \`ps3/dvd_screen_ps3.pkg\`. O pacote contém \`PARAM.SFO\`, \`ICON0.PNG\`, \`PIC1.PNG\`, \`USRDIR/EBOOT.BIN\` e os logos usados pela animação.

## PKG e ISO

O **PKG** é o instalador homebrew para PS3 com CFW/HEN compatível.

O workflow também monta \`dvd_screen_ps3.iso\` como **ISO de dados** com o PKG e os arquivos de identificação. Essa ISO serve para arquivar ou transportar o instalador em uma mídia de dados; ela **não é uma ISO de jogo PS3 inicializável** e não inicia o aplicativo diretamente como um Blu-ray de jogo.

## Assets e créditos

- Logotipo DVD Video: [Wikimedia Commons — DVD-Video Logo.svg](https://commons.wikimedia.org/wiki/File:DVD-Video_Logo.svg). A página indica domínio público por ser um logotipo textual/geométrico, mas também alerta que a marca pode estar sujeita a direitos de marca.
- Logotipo DVD sem VIDEO: [Wikimedia Commons — DVD logo.svg](https://commons.wikimedia.org/wiki/File:DVD_logo.svg). A página também traz observação sobre marca registrada.
- Fundo PIC1: um quadro de [DVD screensaver.webm](https://commons.wikimedia.org/wiki/File:DVD_screensaver.webm), do Wikimedia Commons; a página do arquivo informa CC0 1.0 para a animação, com ressalva de marca para o logotipo.

Os recursos XMB e BMP são gerados pelo script \`tools/generate_assets.py\` em cada build, para manter os arquivos de origem e os créditos documentados no repositório.
