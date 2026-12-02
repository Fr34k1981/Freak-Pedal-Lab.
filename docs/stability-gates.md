# Critérios de estabilidade — Freak Pedal Lab

Este documento define quando uma versão pode ser entregue para teste no Cube Baby e no POCO X6. Compilar o APK, isoladamente, não significa que o áudio USB, MIDI ou o DSP estejam funcionais no hardware.

## Política de entrega

Não solicitar testes manuais intermediários. O usuário só recebe uma versão para instalação quando houver uma candidata de estabilidade, com build limpo, revisão de código e roteiro único de validação.

## Portões obrigatórios

### 1. Integridade do projeto
- Build Android Debug concluído sem erros.
- Nome do artefato corresponde exatamente ao versionName do Gradle.
- Manifesto e permissões coerentes com as funções incluídas.
- Nenhuma exceção silenciosa em operações críticas de áudio.
- Relatório de build e hash do APK registrados antes da entrega.

### 2. USB e MIDI
- Enumerar dispositivos, interfaces, endpoints e permissões sem escrever no equipamento.
- Distinguir endpoint bulk de interrupt; não usar bulkTransfer em endpoint interrupt.
- Reivindicar interface somente durante operação explicitamente iniciada e liberar sempre em finally.
- Tratar desconexão, perda de permissão e falha de abertura sem travar a interface.
- Não transmitir MIDI OUT, SysEx, comandos de preset, IR ou firmware até existir protocolo documentado e procedimento de recuperação.

### 3. Áudio e DSP
- Confirmar a rota efetiva com AudioRecord.routedDevice / AudioTrack.routedDevice; preferência de rota, sozinha, não é confirmação.
- Cancelar captura/reprodução se o dispositivo roteado não corresponder ao USB esperado.
- Evitar fallback silencioso para microfone ou alto-falante interno.
- Processar blocos sem alocação desnecessária no caminho de áudio.
- Medir underruns, overruns, duração de bloco e estabilidade de reprodução.
- Não declarar latência de ida e volta sem loopback físico ou medição equivalente verificável.

### 4. Candidata de estabilidade
- Testes automatizados do DSP: bypass, ganho, saturação, delay, clipping, silêncio, valores extremos e cadeia vazia.
- Testes de ciclo de vida: iniciar/parar repetidamente, pausar/retomar, reconectar e desconectar.
- Testes prolongados sem crescimento contínuo de memória, travamentos ou interrupções.
- Relatório final separando FUNCIONAL, IMPLEMENTADO, EM INVESTIGAÇÃO e NÃO SUPORTADO.

## Estado atual conhecido

| Área | Estado |
|---|---|
| Interface e catálogo de pedais | IMPLEMENTADO; controles locais |
| DSP em blocos e demos sintetizadas | IMPLEMENTADO; não equivale a áudio real da guitarra |
| Inventário USB passivo | IMPLEMENTADO; depende de observação no aparelho |
| Monitor MIDI IN | IMPLEMENTADO parcialmente; somente endpoints bulk são monitorados |
| Captura USB | IMPLEMENTADO; requer validação no dispositivo real |
| Saída USB | IMPLEMENTADO; rota efetiva é verificada antes do tom |
| Processamento em tempo real do áudio da guitarra | EM INVESTIGAÇÃO |
| Latência de ida e volta | EM INVESTIGAÇÃO; ainda não medida |
| Escrita de presets/IR/firmware | BLOQUEADA por segurança |

## Regra de comunicação

Nunca apresentar um controle visual, uma simulação ou um build bem-sucedido como prova de funcionamento físico. Toda afirmação de funcionalidade deve indicar qual teste a sustenta e em qual hardware foi observado.
