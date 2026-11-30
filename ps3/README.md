# DVD Screen — versão nativa para PlayStation 3

Este diretório contém uma implementação própria para PS3. Não é o APK Android convertido: o executável é compilado para a CPU **Cell/PPU** usando PSL1GHT e SDL2 compilada para PPU.

## O que está implementado

- Tela cheia com fundo preto e logotipo DVD em movimento.
- Movimento com passo fixo de 1/120 s, velocidade inicial clássica de 125 px/s e reflexão nas quatro bordas.
- A cor do logotipo muda ao colidir com uma borda.
- Botão visual **VARIAVEIS** desenhado pelo próprio aplicativo.
- Três aparências: DVD Video, DVD clássico e DVD Video Alt.
- Controle: **X** abre/aplica, **O** fecha, direcional para cima/baixo troca a opção e **START** abre/fecha o painel.
- Inicialização do controle é opcional: o vídeo continua mesmo que o emulador não exponha um joystick compatível.
- Logotipo carregado de BMP interno ao pacote; não depende de navegador, rede ou WebView durante a execução.
- Arquivo de diagnóstico `dvd-screen.log` com as etapas da inicialização.

## Compilação

O workflow `.github/workflows/build-ps3.yml` instala PS3DEV/PSL1GHT, compila o SDL2 para PPU e executa os testes de movimento antes do build.

Localmente, com o ambiente PSL1GHT configurado:

```sh
make -C ps3 test audit
make -C ps3 pkg
```

A compilação gera `ps3/dvd_screen_ps3.pkg`. O pacote contém `PARAM.SFO`, `ICON0.PNG`, `PIC1.PNG`, `USRDIR/EBOOT.BIN` e os logos usados pela animação.

## PKG, ISO e formato de pasta

O **PKG** é o instalador homebrew para PS3 com CFW/HEN compatível.

O workflow também monta `dvd_screen_ps3.iso` como **ISO de dados** com o PKG e os arquivos de identificação. Essa ISO serve para arquivar ou transportar o instalador em uma mídia de dados; ela **não é uma ISO de jogo PS3 inicializável** e não deve ser aberta como jogo no aPS3e.

O arquivo `dvd_screen_ps3_folder.zip` é a versão indicada para testar no **aPS3e**. Ele contém a pasta `DVDS00001` diretamente na raiz do ZIP e usa um **fake SELF tipo 4 do PSL1GHT** no lugar do executável NPDRM do PKG. Assim, o teste como homebrew em formato de pasta não depende de um RAP NPDRM.

1. Baixe `dvd_screen_ps3_folder.zip` na página de releases.
2. Extraia o ZIP. Deve aparecer imediatamente a pasta `DVDS00001`.
3. Copie somente essa pasta para `Android/data/aenu.aps3e/files/aps3e/config/games`, usando o gerenciador interno do aPS3e.
4. Atualize a lista de jogos e inicie **DVD Screen**.

**Não use a ISO para abrir o aplicativo no aPS3e.** A ISO é apenas um disco de dados que transporta o PKG. O PKG usa NPDRM e pode exigir a licença RAP correspondente no aPS3e; por isso, para esse teste, use a pasta com fake SELF acima. A FAQ do emulador explica os requisitos de licença para PKG e chave para jogos em pasta: https://github.com/aenu1/aps3e/wiki/FAQ-for-aPS3e_EN.

## Diagnóstico de inicialização

A versão atual grava as etapas da inicialização no arquivo `dvd-screen.log`. No PS3 instalado por PKG, o caminho é `/dev_hdd0/game/DVDS00001/USRDIR/dvd-screen.log`; no formato de pasta, tenta também gravar `dvd-screen.log` no diretório de execução. Se continuar fechando, esse log permite identificar se parou no vídeo SDL, no renderer ou no carregamento das imagens.

## Assets e créditos

- Logotipo DVD Video: [Wikimedia Commons — DVD-Video Logo.svg](https://commons.wikimedia.org/wiki/File:DVD-Video_Logo.svg). A página indica domínio público por ser um logotipo textual/geométrico, mas também alerta que a marca pode estar sujeita a direitos de marca.
- Logotipo DVD sem VIDEO: [Wikimedia Commons — DVD logo.svg](https://commons.wikimedia.org/wiki/File:DVD_logo.svg). A página também traz observação sobre marca registrada.
- Fundo PIC1: um quadro de [DVD screensaver.webm](https://commons.wikimedia.org/wiki/File:DVD_screensaver.webm), do Wikimedia Commons; a página do arquivo informa CC0 1.0 para a animação, com ressalva de marca para o logotipo.

Os recursos XMB e BMP são gerados pelo script `tools/generate_assets.py` em cada build, para manter os arquivos de origem e os créditos documentados no repositório.