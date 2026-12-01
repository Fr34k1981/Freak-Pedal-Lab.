# Pesquisa do protocolo — Cube Baby

## Regra de evidência

Este documento separa o que foi observado no equipamento do que aparece em projetos de terceiros. Um protocolo descrito em código aberto não é automaticamente válido para toda revisão de hardware.

## Observado no equipamento em teste

- Android reconheceu uma conexão cabeada com o nome “Smartlink technology USB 2.0 Device”.
- O aplicativo CubeControl exibiu a identificação “SINCO-CubeBaby”.
- A interface apresentou parâmetros como Type, Gain e Tone, além de controles deslizantes.
- Ainda não houve teste conclusivo com guitarra nem confirmação independente de que os valores enviados alteram o som ou são persistidos na pedaleira.
- Não foi comprovada leitura de memória, backup ou escrita.

## Referências de terceiros a investigar

- `GusCfer/guitar-cubebaby-editor`: https://github.com/GusCfer/guitar-cubebaby-editor
- `MrGariZack/cubecontrol`: https://github.com/MrGariZack/cubecontrol
- `MrGariZack/cubecontrol-app`: https://github.com/MrGariZack/cubecontrol-app
- `wkonda/CubeSuite`: https://github.com/wkonda/CubeSuite
- `pferreir/cuvave-midi`: https://github.com/pferreir/cuvave-midi

## Hipóteses técnicas ainda não validadas

Uma das implementações públicas descreve mensagens SysEx com cabeçalho `00 59`, identificador de comando, comprimento, dados e checksum, além de comandos de identificação, estado, leitura e escrita. Ela também descreve um banco com três slots A/B/C.

Esses detalhes são **referências para investigação**, não especificação confirmada para a unidade em teste. Não implementar comandos destrutivos com base apenas nessa descrição.

## Plano de validação

1. Registrar VID/PID, interfaces USB e endpoints MIDI do dispositivo.
2. Capturar somente tráfego de identificação e operações não destrutivas.
3. Comparar capturas com as implementações públicas.
4. Documentar divergências e revisão/modelo do hardware.
5. Validar leitura repetida e consistência dos dados.
6. Criar backup, calcular hash e verificar restauração apenas em procedimento seguro.
7. Habilitar escrita de parâmetros somente após confirmação independente e leitura de retorno.

## Compatibilidade e licenças

Antes de reutilizar código, verificar licença, autoria, dependências e obrigações de distribuição de cada repositório. Este projeto deve manter implementação e documentação próprias quando necessário.
