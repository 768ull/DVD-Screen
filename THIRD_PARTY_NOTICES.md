# Third-party notices

## DVD Screensaver — bemxio

The repository https://github.com/768ull/dvd-screensaver declares the MIT License, copyright (c) 2022-2024 bemxio.

The DVD vector artwork and the behavior reference were adapted for this native Android implementation. The original MIT notice is reproduced below.

MIT License

Copyright (c) 2022-2024 bemxio

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

## DVD-Screensaver-Simulator

The repository https://github.com/768ull/DVD-Screensaver-Simulator contains the user's own JavaScript implementation used as a behavioral reference. No external web page or JavaScript runtime is shipped in this Android APK.

## Additional native DVD logo variants

The native Android app includes three local logo presentations: "DVD Video" (the existing DVD Video vector), "DVD Classic" (DVD lettering with a disc and center hub, without the VIDEO label), and "DVD Video Alt" (DVD lettering with a separate VIDEO label below the disc). The classic and alternate arrangements are derived from the repository's already-attributed DVD vector artwork; no remote images or runtime web assets are used.


## MiSTer DVD — referência de comportamento da tela de descanso

Projeto de referência: https://github.com/owenb321/MiSTer_DVD (GPL-3.0).

A implementação Android de MisterDvdModule.java reproduz o comportamento descrito publicamente em dvd/idle_logo.sv e docs/idle_screen.md: máscara monocromática, paleta de oito cores, avanço de paleta nas colisões, velocidades re sorteadas e clarão branco de canto. O código RTL Verilog, a ROM idle_logo.mem, a arte binária, o core FPGA e o player DVD não são distribuídos nem executados no APK. Referência consultada em 30 de novembro de 2026.


## dyn4j 6.0.0 — motor de física 2D do minigame Torre CD/DVD

Projeto: https://github.com/dyn4j/dyn4j  
Artefato: org.dyn4j:dyn4j:6.0.0  
Licença: BSD 3-Clause  
Copyright (c) 2010-2026, William Bittle

A biblioteca dyn4j é incluída no APK e utilizada somente para a simulação de corpos rígidos e colisões do minigame de empilhamento. A renderização e a interface continuam implementadas com o Canvas nativo do Android.

BSD 3-Clause License

Copyright (c) 2010-2026, William Bittle
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

* Redistributions of source code must retain the above copyright notice, this
  list of conditions and the following disclaimer.

* Redistributions in binary form must reproduce the above copyright notice,
  this list of conditions and the following disclaimer in the documentation
  and/or other materials provided with the distribution.

* Neither the name of the copyright holder nor the names of its
  contributors may be used to endorse or promote products derived from this
  software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.


## Simple Brick Games — coleção de 14 minijogos clássicos

Projeto original: https://github.com/TobiasBielefeld/Simple-Brick-Games  
Revisão incorporada na compilação: `160cd8d0cee6bba8fad3de27c59ccdfc6d57e14d`  
Copyright © 2015–2016 Tobias Bielefeld. Licença GNU General Public License, versão 3 ou posterior (GPL-3.0-or-later).

O código Java é integrado ao pacote DVD Screen `com.dvd.screen.arcade` durante a compilação pelo script `scripts/import-classic-arcade.sh`. Modificações: abertura por uma entrada própria no catálogo Mini games, identidade visual DVD ARCADE, peças de jogo redesenhadas como discos ópticos CD/DVD, interface em tela cheia e substituição da tela About original por aviso de atribuição. O aplicativo principal permanece nativo e não utiliza WebView. A cópia completa da licença é mantida em `LICENSE` e colocada em `app/src/main/assets/simple_brick_games_license.txt` no APK.
