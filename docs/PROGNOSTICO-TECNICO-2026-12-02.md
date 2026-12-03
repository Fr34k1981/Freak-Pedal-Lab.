# Prognóstico técnico — Freak Pedal Lab (02/12/2026)

## Estado observado no repositório
- Interface Android, catálogo e presets locais: implementados.
- DSP C++/Oboe e streams USB selecionados por IDs do Android: implementados no código, sem prova física no POCO X6.
- Monitoramento de underruns, overruns, XRuns e duração de callback: implementado no código.
- Identificação Cube Baby via CMD_INFO: tentativa somente leitura implementada; ainda depende de resposta da revisão física.
- Modelos NAM/IR: inspeção básica de arquivos implementada; carregamento NAM, convolução IR e integração OAuth TONE3000 não estão concluídos.
- Looper e afinador no DSP externo: não implementados; permanecem bypass.
- Pitch Shifter: permanece em bypass técnico; o protótipo anterior não fazia mudança real de altura e foi desativado até existir algoritmo adequado.
- Controle de parâmetros da pedaleira por MIDI: não validado e escrita permanece bloqueada.

## Situação do CI
A versão 0.30.3 foi aprovada no GitHub Actions (execução 47000892149): testes automatizados, compilação Android/NDK e upload do APK concluídos com sucesso. Isso valida o build, não o caminho de áudio no hardware. A 0.30.3 mantém Pitch Shifter, Looper e afinador em bypass técnico. A 0.30.4 amplia o buffer do Delay para sustentar até 750 ms em toda a faixa de amostragem aceita (8–192 kHz); sua validação de CI ainda está pendente.

## O que falta para uma primeira versão realmente utilizável
1. Build 0.30.4 verde (testes automatizados + compilação C++/NDK + APK).
2. Uma sessão física no POCO X6: provar entrada e saída USB simultâneas, som audível, rota correta e ausência de fallback interno.
3. Medir 10 minutos de áudio contínuo, latência de ida e volta, XRuns/underruns, desconexão e reconexão.
4. Corrigir incompatibilidades descobertas no teste físico e repetir somente os testes afetados.
5. Ajustar a qualidade sonora dos efeitos prioritários por audição com guitarra real.
6. Fazer uma versão candidata (RC) e uma rodada final de estabilidade.

## Estimativa por cenário
- **Cenário favorável:** Android/Oboe abre as duas rotas USB da Cube Baby e o teste de áudio passa. MVP externo com cadeia básica e 8–12 efeitos prioritários: cerca de 3–6 dias úteis de engenharia e validação.
- **Cenário intermediário:** uma das rotas USB não abre, há conflito de taxa/canais ou latência/XRuns. Investigar alternativa de roteamento, corrigir e repetir: aproximadamente 1–3 semanas.
- **Cenário difícil:** a Cube Baby/revisão do usuário não expõe áudio USB compatível com a rota Android necessária, ou não há bypass/neutralização confiável do DSP nativo. Pode exigir mudança de arquitetura ou hardware/interface de áudio diferente: 3–6 semanas ou redefinição do escopo.

Os prazos são estimativas de esforço, não datas garantidas. A maior incerteza é compatibilidade real de áudio USB e comportamento da revisão física da pedaleira.

## Definição de “finalizado”
- **MVP externo:** guitarra entra por USB, é processada no celular e retorna por USB com áudio audível e latência aceitável.
- **MVP híbrido:** além do externo, o app controla com segurança os recursos nativos realmente suportados pela revisão Cube Baby, sem comandos de memória não validados.
- **Produto completo:** biblioteca NAM carregável, IR convolution, presets, exportação/importação, Looper, afinador e estabilidade prolongada. Isso é uma fase posterior, não deve ser confundida com o primeiro MVP.

## Recomendação de escopo
Priorizar o MVP externo com cadeia clássica (Overdrive, Distortion, Fuzz, Boost, Chorus, Phaser, Tremolo, Delay, Reverb, Compressor, EQ e Noise Gate). Deixar NAM/TONE3000, Looper, afinador avançado e pitch shifting de qualidade para depois de provar o caminho de áudio.
