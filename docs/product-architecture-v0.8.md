# Freak Pedal Lab — arquitetura funcional 0.8.x

## Princípio do produto

Preservar todos os recursos nativos do modelo físico detectado e organizá-los em páginas conectadas por um único estado de timbre. A interface não deve inventar uma cadeia DSP reordenável quando o hardware tem cadeia fixa.

## Perfil de hardware inicial

Perfil selecionado: **M-VAVE / Cuvave CUBE Baby padrão** (VID 0x301A / PID 0x5555 observado no POCO X6; nome USB SmartlinkTechnology USB2.0 Device).

Não misturar neste perfil recursos de CUBE BABY AC, Bass ou outras pedaleiras. Variantes só entram como perfis separados após identificação confiável.

### Recursos que precisam permanecer disponíveis

- **Preamp / amp models:** 9 posições TYPE, com GAIN e TONE.
  1. Power-Zone Clean — Clean
  2. US Gold 100 Clean — Clean
  3. Two Stone Coral OD — Overdrive
  4. Doctor3 B — Overdrive
  5. Cali JP A — Overdrive
  6. Day Tripper OD — Distortion
  7. Shittcow Dist — Distortion
  8. Wo Stone Coral OD — Distortion
  9. Mr Smith Dist — Distortion
- **Modulação:** Chorus (valores 0–6), desligada no centro (7–8), Phaser (9–15).
- **Delay:** TIME (0–31), FB (0–127), MIX (0–118); MIX em zero desliga o efeito.
- **Reverb:** 0–15; zero desliga.
- **IR CAB:** valor 0 desliga; valores 1–8 selecionam os oito gabinetes de fábrica.
  1. Line 6 Vetta — 1×12
  2. Marshall 1960AV — 4×12
  3. Marshall 1960A T75 / LA610 — 4×12
  4. VHT Deliverance — 2×12
  5. Soldano — 2×12
  6. Peavey 5150 + Mesa Oversized — 4×12
  7. JSX KT77 + Mesa Stiletto / AKG C1000 — 4×12
  8. Diezel V30 SM57 / Soldano HR PowerAmp — 4×12
- **Volume master:** 0–127.
- **Presets A/B/C:** três slots físicos independentes.
- **Footswitches:** A alterna IR/Reverb; B alterna Delay/Mod; C alterna Tone/Preamp; seleção de preset e funções long-press precisam ser documentadas no perfil de hardware.
- **Afinador:** recurso nativo, a ser exposto na página Ferramentas quando o fluxo de ativação e a leitura forem validados.

## Organização da aplicação

| Página | Responsabilidade | Estado compartilhado |
|---|---|---|
| Pedal | Visão geral, knobs e blocos físicos | Todos os parâmetros ativos |
| Amplificadores | TYPE, GAIN, TONE e os nove modelos | Preamp do timbre atual |
| Efeitos | Chorus/Phaser, Delay, Reverb e chaves A/B | MOD, TIME, FB, MIX, REVERB, delaySection |
| IR Studio | Catálogo, slots, importação WAV, backup e exportação | CAB, irSection e arquivo IR selecionado |
| Presets | A/B/C, biblioteca, copiar, comparar, desfazer/refazer | Snapshot completo de 13 parâmetros por slot |
| Palco / repertório | Música, BPM, divisão de delay e atribuição A/B/C | Preset + metadados da música |
| USB / dispositivo | Identificação, conexão, leitura, diagnóstico e operações confirmadas | Estado da sessão do dispositivo |

Qualquer mudança feita em Amplificadores, Efeitos ou IR deve atualizar a mesma representação de timbre mostrada na página Pedal. Salvar em A/B/C deve guardar o snapshot completo; carregar uma cena deve repor todos os parâmetros e estados de seção.

## Modelo de parâmetros validado nas referências

A implementação de referência ToneHub/CubeControl documenta os parâmetros do slot A/B/C nos offsets 0–12:
`type, gain, tone, reverb, feedback, volume, time, mix, modulation, cabinet, irSection, delaySection, toneSection`.

Limites reportados:
- TYPE 0–8
- GAIN 0–7
- TONE 0–15
- REVERB 0–15
- FB 0–127
- VOLUME 0–127
- TIME 0–31
- MIX 0–118
- MOD 0–15
- CABINET 0–8
- chaves de seção 0/1

A camada `CubeBabyCatalog.kt` contém o catálogo legível de modelos e gabinetes para o perfil padrão. Os parâmetros são armazenados sob chaves comuns `live.*`, para que as páginas não mantenham cópias divergentes.

## IR Studio — regras para a próxima fase

O núcleo aberto ToneHub descreve processamento de WAV mono, PCM 16/24/32-bit ou float32, conversão para 48 kHz e janela de 512 amostras para o caminho live. O setor de ROM possui 4096 bytes e a escrita substitui o conteúdo do slot escolhido.

Fluxo obrigatório antes de habilitar escrita:
1. selecionar o slot explicitamente;
2. ler e salvar backup do setor atual;
3. validar RIFF/WAVE, taxa, canais, profundidade e amostras;
4. converter e pré-visualizar o IR;
5. mostrar confirmação com slot e aviso de sobrescrita;
6. gravar em operação isolada;
7. ler novamente e comparar o conteúdo;
8. só então selecionar o gabinete correspondente e verificar o resultado.

Não executar importação de IR, erase, escrita de memória ou firmware até a comunicação USB-MIDI do dispositivo deste usuário ser validada ponta a ponta.

## Segurança e níveis de operação

- **Offline/local:** editar parâmetros, criar timbres, comparar e guardar cenas no celular.
- **Conectado/leitura:** identificar dispositivo, ler presets e fazer backup.
- **Ao vivo:** alterar RAM após handshake e confirmação de compatibilidade.
- **Persistência:** salvar presets na memória após backup e confirmação.
- **IR ROM:** operação de maior risco; backup obrigatório, confirmação de slot e verificação de retorno.

A tela deve mostrar claramente qual desses estados está ativo. Nunca apresentar controles locais como se estivessem alterando o pedal.

## Referências estudadas

- M-VAVE — página oficial do CUBE BABY: https://www.m-vave.com/product?id=cube-baby
- Manual CUBE BABY — painel, preamps, MOD, delay, reverb e IR: https://www.manualslib.com/manual/4591693/M-Vave-Cube-Baby.html
- CubeControl app — editor visual, stage, biblioteca e IR workflow: https://github.com/MrGariZack/cubecontrol-app
- ToneHub hardware core — protocolo, presets, parâmetros e IR WAV/ROM: https://github.com/MrGariZack/cubecontrol
- CubeSuite Android — referência de leitura de presets e controles: https://github.com/wkonda/CubeSuite
- Editor Python independente: https://github.com/GusCfer/guitar-cubebaby-editor

## Licenças e reutilização

Estudar os fluxos e conceitos das referências não significa copiar código. CubeSuite declara GPL-3.0; ToneHub core declara MIT; CubeControl app não declara uma licença reconhecida nos metadados consultados. O Freak Pedal Lab mantém implementação própria e deve respeitar licenças e atribuições antes de reutilizar qualquer código ou recurso.
