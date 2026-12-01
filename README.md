# DVD Screen And Much More

Aplicativo Android nativo que reproduz o protetor de tela clássico do logotipo DVD Video.

## O que está implementado

- Interface 100% nativa em Java/Android (View, Canvas e VectorDrawable), sem WebView, navegador ou conteúdo remoto.
- Orientação horizontal (paisagem fixa), tela cheia imersiva e tela mantida ligada durante a animação.
- Animação bloqueada durante a abertura: o logotipo fica parado na posição inicial enquanto o Android abre a tela; o movimento só é liberado automaticamente após 1,6 segundo, quando a Activity tem foco e o layout permanece estável por oito quadros. Ao sair do app, a animação pausa; ao retornar, repete a espera.
- Fundo preto; o logotipo DVD quica nas quatro bordas e muda para uma cor viva aleatória ao colidir.
- Movimento na velocidade clássica aproximada de 125 dp/s, baseada nos 2 pixels por intervalo de 16 ms do simulador original, com passos fixos de 1/120 s; atrasos longos são descartados em vez de virarem saltos ou acelerações. A animação não consome quadros enquanto está bloqueada.
- Logo vetorial incluído dentro do APK. O app funciona offline.
- Botão circular de configurações no canto superior direito, desenhado pela própria interface do DVD Screen com Canvas. Os painéis são cartões compactos e centralizados, com margens ao redor para preservar a animação ao fundo; as opções de aparência ficam em três colunas e os controles interativos em duas. A tela inclui as cinco skins originais de DVD/CD, três opções extras em emoji (CD 💿, DVD 📀 e disquete 💾) e um prato metálico de HD mecânico com a inscrição **[Rígido]** e um único reflexo suave de luz. Não usa o widget Button nem o AlertDialog do sistema. As escolhas são salvas no aparelho.
- Botão translúcido **Mini games** no canto superior esquerdo, independente das configurações. Ele abre um catálogo compacto em um cartão flutuante. O **Jogo da Velha** usa 💿 (CD) e 📀 (DVD), permite duas pessoas no mesmo aparelho ou partida contra a CPU, destaca a linha vencedora e mantém placares separados. O **Jogo da Memória** embaralha três pares (💿, 📀 e 💾), conta as tentativas e mantém as cartas combinadas visíveis. O **Empilhamento CD/DVD** é um jogo de física 2D em vista lateral: cada mídia é desenhada como uma faixa horizontal fina com borda e pequeno rebaixo central, sem mostrar a face circular. A física é calculada pelo motor Java dyn4j 6.0.0, integrado apenas à lógica deste minigame: cada mídia é um corpo rígido dinâmico com massa, gravidade, atrito, restituição e colisões reais com as outras mídias e com o pedestal. A detecção contínua de colisão é ativada para os discos soltos, reduzindo atravessamentos em quedas rápidas. Uma junta angular permite que as mídias inclinem e deslizem, mas limita o ângulo para que continuem representadas de lado, sem ficarem em pé. As mídias permanecem dinâmicas depois do contato e podem ser deslocadas ou derrubadas por novas colisões. O pedestal é estreito: errar a torre faz o disco cair e consumir uma vida. Existem quatro vidas, duas 📀 para DVDs e duas 💿 para CDs; cada disco perdido remove a vida do seu próprio tipo, e a partida só termina quando as quatro acabam. A câmera acompanha a altura, a velocidade aumenta, há bônus por alinhamento, recorde local, sons de encaixe/queda e reinício. Toque/clique solta o disco e a tecla Espaço também funciona. O **Jogo de Dama** usa um tabuleiro de 8×8 e as peças são literalmente os emojis 💿 (CD) e 📀 (DVD), com captura obrigatória, sequência de capturas, promoção a dama e dois modos: P1 💿 contra P2 📀 ou P1 💿 contra a máquina (CPU). No catálogo, o acesso à Dama usa um único ícone lateral de disco com duas camadas coloridas, sem sobrepor emojis ao texto. O seletor **Variáveis** preserva as nove skins originais e acrescenta duas skins tipográficas selecionáveis **DVD** e **CD** na categoria **Originais**. Nessas duas opções, a própria palavra é o objeto animado que quica pela tela e muda de cor, sem ilustração de disco nem logotipo gráfico separado. Também inclui as categorias **Alfabeto (A–Z)** e **Números (1–100)**. Também inclui as categorias **Alfabeto (A–Z)** e **Números (1–100)**. Cada letra e cada número pode ser selecionado como uma skin tipográfica própria; a cor inicial é individual e o sistema de cores automático também troca a cor da letra ou do número quando o logotipo colide com as bordas. As grades são roláveis para caber na tela.

## Referências usadas

A lógica de colisão e mudança de cor foi portada das implementações deste proprietário:

- [DVD-Screensaver-Simulator](https://github.com/768ull/DVD-Screensaver-Simulator) — movimento por eixos, inversão de direção e mudança de cor nas colisões.
- [dvd-screensaver](https://github.com/768ull/dvd-screensaver) — fundo preto, logotipo vetorial DVD e cores aleatórias após mudar de direção.

O segundo repositório declara licença MIT. O aviso de copyright e a licença foram preservados em THIRD_PARTY_NOTICES.md.

## Motor de física do minigame

- **dyn4j 6.0.0** (`org.dyn4j:dyn4j`) é incluído no APK para simular exclusivamente o empilhamento CD/DVD. É uma biblioteca de física e colisão 2D em Java, sem motor gráfico próprio e sem bibliotecas nativas; o desenho continua sendo feito pelo Canvas nativo do Android. A licença BSD-3-Clause está registrada em `THIRD_PARTY_NOTICES.md`.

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

- Android 7.0 (API 24) ou superior.
- Java 17 e Android SDK Platform 36 para compilar.

## Ícone do aplicativo

O ícone foi ajustado para usar um desenho vetorial azul (#168BFF) sobre fundo preto, com margens de segurança para evitar cortes nos formatos quadrado, circular e adaptativo do Android. O texto DVD VIDEO também usa o azul. O nome “DVD Screen” exibido pelo launcher ao lado/abaixo do ícone continua sendo renderizado pelo próprio Android e segue a cor do tema do sistema.


## Módulos de animação

O aplicativo possui três módulos nativos selecionáveis em Configurações → Módulos:

- **Padrão:** mantém a animação original do DVD Screen.
- **MiSTer DVD:** reimplementa para Android o comportamento documentado da tela de descanso do MiSTer DVD: logo monocromática de um bit, paleta de oito cores por colisão, pequenas variações de velocidade e clarão branco quando os dois eixos atingem uma quina no mesmo passo.
- **DVD Engine:** motor nativo Java/Android com passos fixos, colisões, restituição, gravidade, flutuação e interação por toque.

A escolha do módulo é salva no aparelho. O APK não inclui FPGA, Quartus, player MPEG-2, decodificadores ou bibliotecas de reprodução do MiSTer; somente a lógica visual de idle logo foi reimplementada para Android.


## DVD Arcade nativo

O catálogo **Mini games** inclui agora 14 jogos implementados de forma independente no próprio projeto, em Java e Canvas do Android. Não há código de jogos de terceiros importado, download de fontes externas durante a compilação, WebView ou pacote adicional. O motor, a renderização, os controles e as regras ficam dentro do aplicativo.

Os 14 modos são:
1. **Tanques:** mova o blindado, desvie dos disparos e elimine os tanques adversários.
2. **Rebatedor:** controle a plataforma, rebata a bola e destrua os blocos.
3. **Rebatedor duplo:** mantenha a bola em jogo usando as plataformas superior e inferior.
4. **Passagem:** atravesse a barreira móvel e conduza a bola até o topo.
5. **Corrida:** desvie dos veículos em duas faixas.
6. **Corrida 3 pistas:** troque entre três faixas para evitar colisões.
7. **Túnel:** sobreviva mantendo o jogador dentro da abertura que se desloca.
8. **Chuva de blocos:** atire nos blocos que descem antes que atinjam a base.
9. **Linhas:** encaixe os disparos e complete linhas para removê-las.
10. **Contra-ataque:** destrua a formação invasora enquanto evita os projéteis inimigos.
11. **Cobra:** recolha os pontos, cresça e evite paredes e o próprio corpo.
12. **Travessia:** atravesse as pistas móveis sem colidir com os veículos.
13. **Combinação:** escolha a faixa e ajuste os alvos para combinar as peças que caem.
14. **Blocos:** encaixe e gire peças para completar linhas.

A seleção é feita pelas setas anterior/próximo no cabeçalho. **JOGAR** inicia o modo escolhido; o controle de ação dispara, gira ou confirma conforme o jogo. Os comandos também aceitam teclado/controles direcionais. Cada modo tem pontuação, recorde local, níveis e vidas quando aplicável. O botão **SAIR** retorna diretamente ao DVD Screen.

A implementação atual é uma reinterpretação própria das mecânicas gerais desses gêneros de jogos. Nenhuma classe, recurso gráfico ou arquivo executável do projeto externo de 14 jogos é incorporado ao APK.
