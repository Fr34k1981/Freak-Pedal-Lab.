# Próximas 10 etapas — Freak Pedal Lab

Data da pesquisa: 2026-12-02

## Diretriz

O produto terá três caminhos independentes, que só serão combinados depois de comprovados:

1. **Nativo Cube Baby:** controlar os recursos internos do hardware, preservando o firmware.
2. **DSP externo Android:** receber áudio da guitarra, processar no celular e devolver áudio ao equipamento.
3. **Híbrido:** combinar blocos nativos e externos apenas se o roteamento e o bypass do hardware forem confirmados.

Não presumir que o Cube Baby AC, Cube Baby padrão e outros produtos M-VAVE compartilham mapa de memória, parâmetros ou firmware.

## As 10 etapas

### 1. Matriz de compatibilidade e auditoria de referências
- Identificar revisão/modelo exato a partir de USB descriptors, identificadores e documentação.
- Comparar o projeto cubebaby-editor (MIT), que documenta captura USB Audio/MIDI e protocolo SysEx para Cube Baby AC.
- Separar fatos confirmados no Cube Baby do usuário de fatos observados apenas em Cube Baby AC.
- Registrar licença, versão, hardware-alvo, formato de modelo e restrições de cada projeto estudado.

**Entrega:** matriz de evidências e riscos; nenhuma escrita no dispositivo.

### 2. Camada USB resiliente
- Separar descoberta, permissão, abertura, reivindicação e liberação de interfaces.
- Corrigir tratamento específico por tipo de endpoint (bulk, interrupt, isochronous).
- Lidar com reconexão, perda de permissão, suspensão e desconexão durante operação.
- Evitar tomar posse de interfaces que o Android Audio esteja usando.

**Entrega:** gerenciador USB com estados explícitos e logs reproduzíveis.

### 3. Protocolo nativo Cube Baby em modo leitura
- Usar documentação e capturas de tráfego de referência, nunca enviar comandos desconhecidos.
- Identificar mensagens MIDI/SysEx, framing, checksum/packing e diferenças entre modelos.
- Primeiro reconhecer respostas espontâneas e tráfego de leitura comprovado.
- Implementar parser com testes unitários e amostras de mensagens versionadas.

**Entrega:** parser testado e relatório de compatibilidade; escrita permanece bloqueada.

### 4. Áudio USB real — caminho de ida e volta
- Confirmar formato, canais, taxa e endpoints realmente aceitos pela revisão do pedal.
- Avaliar rota Android AudioManager/AudioRecord/AudioTrack e, se necessário, caminho USB Host nativo.
- Não tratar enumeração de endpoint isochronous como prova de streaming.
- Confirmar rota efetiva de entrada e saída, sem fallback silencioso para microfone/alto-falante interno.

**Entrega:** captura e reprodução reais demonstradas por logs e teste de sinal.

### 5. Motor de áudio de baixa latência
- Prototipar Oboe/AAudio no NDK, com performance LowLatency, modo Exclusive quando concedido, 48 kHz quando suportado e callbacks curtos.
- Usar buffers pré-alocados, ring buffers e comunicação lock-free entre entrada, DSP e saída.
- Medir xrun/underrun, carga de CPU, tamanho de burst e latência.
- Medir ida e volta por loopback físico; não inferir latência apenas pela configuração solicitada.

**Entrega:** engine nativo estável, relatório de latência e perfil do POCO X6.

### 6. DSP clássico confiável
- Substituir aproximações frágeis por blocos DSP dedicados: filtros, waveshaping, compressor, modulações, delay, reverb, gate, EQ e pitch.
- Definir parâmetros com unidades, limites, suavização e comportamento bypass.
- Validar clipping, DC offset, estabilidade numérica, caudas de delay/reverb e mudança de parâmetros sem estalos.
- Cadeia com ordem livre, bypass por bloco, ganho de entrada/saída e medição de nível.

**Entrega:** cadeia DSP com testes de áudio determinísticos e presets reproduzíveis.

### 7. Modelos neurais e IR — integração por formato
- Integrar primeiro NeuralAmpModelerCore (MIT) como motor C++ para arquivos NAM compatíveis.
- Planejar compatibilidade explícita A1/A2; A2 é arquitetura atual da comunidade NAM/TONE3000 e exige runtime correspondente.
- Tratar IR WAV como bloco de convolução separado; não confundir IR com modelo NAM.
- Estudar PedalNetRT como referência de modelagem de saturação; sua licença GPL-3.0 exige análise antes de incorporar código derivado.
- Não prometer suporte a AIDA-X, Proteus ou outros formatos sem runtime e testes próprios.

**Entrega:** carregador validado para um formato por vez, com modelos de teste licenciados.

### 8. Catálogo e integração TONE3000
- Preferir os fluxos oficiais Select/Load Tone ou OAuth 2.0 + PKCE.
- Não embutir secret key em APK; credenciais secretas só em serviço seguro de backend. Client ID publicável pode ficar no cliente.
- Consultar API oficial para metadados, modelos e bibliotecas do usuário; tratar rate limits, expiração e erros.
- Mostrar criador, formato, arquitetura, tamanho, licença e créditos. Não espelhar nem transformar o catálogo TONE3000 em catálogo concorrente.
- Download de cada modelo deve ocorrer por ação do usuário, com armazenamento local, hash e validação.

**Entrega:** descoberta/autorização documentada e primeiro fluxo de importação autorizado.

### 9. Presets, cenas e modo híbrido
- Criar formato próprio de preset versionado, com cadeia DSP, modelos/IRs, parâmetros, metadados e hashes.
- Salvar/exportar/importar sem sobrescrever arquivos existentes.
- Mapear A/B/C e parâmetros nativos somente após protocolo validado.
- Criar roteamento Native / External DSP / Hybrid, com diagrama claro de onde o sinal é processado.
- Detectar e evitar duplicação de amp/cab/efeitos e feedback de áudio.

**Entrega:** presets locais e modos de sinal sem prometer escrita no hardware não comprovada.

### 10. Candidata de estabilidade e validação conjunta
- Testes automatizados de parser, DSP, formatos e gerenciamento de estado.
- Testes prolongados de áudio, reconexão, aquecimento, memória, bateria, CPU e falhas.
- Verificar logs de underrun/overrun, ausência de crash e recuperação após desconexão.
- Gerar APK, hash, changelog, matriz FUNCIONAL/IMPLEMENTADO/EM INVESTIGAÇÃO/NÃO SUPORTADO.
- Só então solicitar um único ciclo de testes do usuário com guitarra e Cube Baby.

**Entrega:** versão candidata à estabilidade, roteiro único e relatório de limitações conhecidas.

## Referências técnicas estudadas

- Cube Baby Editor (MIT; foco declarado em Cube Baby AC): https://github.com/walbertfreitas/cubebaby-editor
- NeuralAmpModelerCore (MIT): https://github.com/sdatkinson/NeuralAmpModelerCore
- NAM A2: https://www.neuralampmodeler.com/post/architecture-a2
- TONE3000 API e OAuth 2.0 + PKCE: https://www.tone3000.com/api
- TONE3000 API terms: https://www.tone3000.com/api/terms
- TONE3000 API examples: https://github.com/tone-3000/api
- PedalNetRT (GPL-3.0; referência para saturação): https://github.com/GuitarML/PedalNetRT
- Android Oboe low-latency guide: https://developer.android.com/games/sdk/oboe/low-latency-audio
- Android audio latency guidance: https://source.android.com/docs/core/audio/latency/app

## Decisões técnicas já tomadas

- Oboe/AAudio será o caminho preferencial para o DSP de baixa latência; AudioTrack/AudioRecord ficam como ferramentas diagnósticas/protótipo, não como engine final de guitarra.
- NeuralAmpModelerCore é o candidato principal para NAM; não escrever runtime neural do zero.
- TONE3000 deve ser integrado por API oficial e sob seus termos, não raspado nem espelhado.
- PedalNetRT é referência de pesquisa, não dependência automática: licença GPL-3.0 e foco em modelos de saturação precisam ser avaliados.
- A cadeia de pedais de 18 efeitos continua como catálogo de efeitos DSP clássicos; modelos NAM/IR são blocos adicionais e não substituem todos os efeitos.
- Não escrever presets, IRs ou firmware da Cube Baby até backup e protocolo específico da revisão do usuário serem validados.
