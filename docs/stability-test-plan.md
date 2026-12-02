# Plano consolidado de estabilidade — Freak Pedal Lab

Este plano é para uma única rodada de teste físico, depois de build e testes automatizados verdes. Não executar gravações de memória, presets, IR ou firmware.

## 1. Conexão e identificação
- Conectar Cube Baby por USB-C ao POCO X6.
- Confirmar VID/PID e interfaces.
- Executar identificação MIDI CMD_INFO somente leitura.
- Resultado esperado: resposta SysEx com checksum válido ou diagnóstico explícito de ausência de resposta. Ausência de resposta não será tratada como prova de incompatibilidade.

## 2. Áudio USB
- Confirmar que Android expõe entrada e saída USB Audio.
- Iniciar loopback Oboe e confirmar os IDs de entrada/saída selecionados.
- Tocar guitarra por 60 segundos com cadeia vazia.
- Verificar se o sinal chega à saída e se não há fallback para microfone/alto-falante internos.
- Registrar underruns, overruns, XRuns, burst e buffer.

## 3. DSP
- Testar um efeito por vez: Overdrive, Distorção, Fuzz, Boost, Chorus, Flanger, Phaser, Tremolo, Vibrato, Delay, Reverb, Compressor, Wah, EQ e Noise Gate.
- Confirmar bypass individual, parâmetros, ordem da cadeia e áudio sem clipping persistente.
- Pitch Shifter é experimental; Looper e afinador permanecem fora do aceite do DSP nesta rodada.

## 4. Estabilidade
- Executar 10 minutos de áudio contínuo com cadeia de 3 efeitos.
- Desconectar USB durante o fluxo; confirmar encerramento seguro.
- Reconectar e reiniciar sem reiniciar o telefone.
- Verificar que a aplicação não trava, não reproduz áudio antigo após underrun e não muda silenciosamente para o microfone/alto-falante do celular.

## 5. Critérios mínimos para candidato estável
- Nenhum crash ou ANR.
- Entrada e saída efetivamente roteadas para USB.
- Nenhum fallback para dispositivos internos.
- Nenhum crescimento contínuo de underruns/overruns após estabilização.
- Sem XRuns recorrentes em carga normal.
- Sem áudio antigo, ruído digital ou clipping contínuo.
- Relatório de teste salvo com modelo/revisão do pedal, versão Android, taxa de amostragem e resultados.

## Segurança
Não enviar comandos de escrita SysEx. Não gravar IR, preset, memória ou firmware. Não usar mapa de memória de outro modelo Cube Baby sem identificação inequívoca da revisão.
