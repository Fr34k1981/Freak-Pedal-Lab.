# Freak Pedal Lab

Projeto independente de pesquisa e desenvolvimento de ferramentas para a pedaleira Cuvave/M-VAVE Cube Baby.

## Objetivo

Construir ferramentas próprias para identificar o dispositivo, compreender sua comunicação USB-MIDI, visualizar e editar parâmetros de forma controlada e organizar presets — preservando o equipamento e o firmware original.

## Componentes planejados

- **Freak Core:** camada de comunicação e interpretação do protocolo.
- **Freak Mobile:** interface Android, com prioridade para conexão USB-OTG.
- **Freak Studio:** interface desktop para Windows.
- **Freak Presets:** organização, importação e exportação de presets.
- **Freak IR Lab:** pesquisa e gerenciamento seguro de respostas de impulso (IR).
- **Freak Firmware Lab:** pesquisa de firmware, sem gravação até existir método de recuperação comprovado.

## Estado atual

- Projeto e repositório criados.
- Um POCO X6 reconheceu a pedaleira conectada por cabo como “Smartlink technology USB 2.0 Device”.
- O aplicativo CubeControl exibiu a identificação “SINCO-CubeBaby” e controles de parâmetros.
- **Ainda não foi comprovado** que alterações feitas na interface são transmitidas e aplicadas à pedaleira, nem que a leitura/escrita de memória funciona neste equipamento.

## Estratégia de desenvolvimento

1. Documentar o hardware e as referências disponíveis.
2. Identificar o dispositivo e validar a comunicação de forma passiva.
3. Implementar leitura segura e registrar capturas reproduzíveis.
4. Criar e validar backup antes de qualquer operação de escrita.
5. Só então testar edição de parâmetros, com confirmação explícita e verificação posterior.

## Segurança

A prioridade é preservar a pedaleira. Nenhum comando de apagar, gravar memória, enviar IR ou atualizar firmware deve ser executado durante a fase inicial. Não conectar ou enviar comandos desconhecidos ao dispositivo. Consulte [docs/safety.md](docs/safety.md).

## Documentação

- [Arquitetura](docs/architecture.md)
- [Pesquisa do protocolo](docs/protocol-research.md)
- [Segurança e testes](docs/safety.md)

## Referências abertas

Este projeto estuda referências públicas de código e documentação. Elas não são prova de compatibilidade com todas as revisões de hardware. Consulte a documentação de pesquisa antes de reutilizar código ou formatos.

- https://github.com/MrGariZack/cubecontrol-app
- https://github.com/MrGariZack/cubecontrol
- https://github.com/GusCfer/guitar-cubebaby-editor
- https://github.com/wkonda/CubeSuite

O Freak Pedal Lab é um projeto independente e não é afiliado à Cuvave ou à M-VAVE.


## Evolução do Freak Mobile 0.8.0

A versão 0.8.0 organiza o perfil Cube Baby padrão em páginas conectadas: Pedal, Amplificadores, Efeitos, IR CAB e Presets. O catálogo local inclui os nove modelos de preamp e os oito gabinetes IR de fábrica, além dos parâmetros de Chorus/Phaser, Delay, Reverb e Volume.

O catálogo e os limites dos controles estão documentados em [docs/product-architecture-v0.8.md](docs/product-architecture-v0.8.md).

**Limite atual:** as páginas compartilham parâmetros locais no celular. A seleção de modelos e gabinetes ainda não grava na pedaleira. Importação WAV/IR, backup de setores e escrita USB-MIDI continuam bloqueados até a validação do protocolo no hardware deste projeto.

## Referência externa: UltraRig (análise de compatibilidade)

O UltraRig é um projeto de firmware alternativo e editor para Tank-G, Tank-B, Black Box e Tank Mini. **Não há compatibilidade declarada com a Cube Baby/SINCO-CubeBaby identificada neste projeto. Não instalar firmware UltraRig na Cube Baby.**

Recursos estudados como referência de experiência de usuário:
- Cadeia de efeitos reordenável e possibilidade de ramificações paralelas.
- Cenas por preset, com estados diferentes para uso ao vivo.
- Ações configuráveis dos footswitches (toque curto, duplo e longo).
- Biblioteca/importação/exportação de presets e gerenciamento de IRs/capturas.
- Indicadores de carga de processamento, estado da conexão e diagnóstico.
- Editor móvel e editor desktop com conceitos de interface compartilhados.

Limites de reutilização:
- O código-fonte do UltraRig não está publicado no repositório indicado pela página; a licença divulgada é PolyForm Noncommercial 1.0.0. O Freak Pedal Lab não copia código, firmware, arquivos ou recursos proprietários do UltraRig.
- Podemos estudar conceitos de interface e implementar soluções próprias, respeitando licenças e compatibilidade.
- A cadeia reordenável e as cenas A/B/C adicionadas ao Freak Mobile nesta etapa são **configurações locais de interface**. Não alteram a cadeia DSP nem são enviadas à Cube Baby.
- O UltraRig usa recursos específicos do hardware e firmware das pedaleiras suportadas; seus arquivos de firmware, parâmetros e procedimentos de instalação não são intercambiáveis com os da Cube Baby.

Fontes consultadas:
- https://ultrarig.app/pt/
- https://github.com/manuaguirre9/ultrarig/releases/tag/alpha14
- https://ultrarig.app/privacy

Data da análise: 2026-12-01.