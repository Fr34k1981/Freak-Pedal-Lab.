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
