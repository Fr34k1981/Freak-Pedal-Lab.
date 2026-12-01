# Pesquisa do protocolo — Cube Baby

## Regra de evidência

Este documento separa o que foi observado no equipamento do que aparece em projetos de terceiros. Um protocolo descrito em código aberto não é automaticamente válido para toda revisão de hardware.

## Observado no equipamento em teste

### Identificação USB — Freak Mobile 0.1.0

O inventário passivo foi realizado no Android com permissão USB concedida. O aplicativo enumerou o dispositivo, sem abrir endpoints nem transmitir dados.

- Caminho reportado: `/dev/bus/usb/002/002` (identificador de sessão; pode mudar a cada conexão).
- VID: `0x301A`.
- PID: `0x5555`.
- Fabricante: `SmartlinkTechnology`.
- Produto: `USB2.0 Device`.
- Interfaces: 7.
- Permissão Android: concedida.

Resumo das interfaces observadas:

| Interface | Classe | Subclasse | Protocolo | Endpoints observados |
|---|---:|---:|---:|---|
| 0 | 1 | 1 | 0 | nenhum reportado |
| 1 | 1 | 2 | 0 | nenhum reportado |
| 2 | 1 | 2 | 0 | OUT isócrono `0x02` |
| 3 | 1 | 2 | 0 | nenhum reportado |
| 4 | 1 | 2 | 0 | IN isócrono `0x82` |
| 5 | 1 | 1 | 0 | nenhum reportado |
| 6 | 1 | 3 | 0 | IN interrupt `0x83`; OUT interrupt `0x03` |

A interface 6 é uma **candidata** a interface de controle/MIDI, mas a classificação ainda não está confirmada. Os códigos de classe/subclasse, isoladamente, não provam que o endpoint transporta MIDI USB. É necessário examinar os descritores de interface e seus descritores de classe específicos (incluindo possíveis descritores MIDI Streaming) e confirmar o formato do tráfego.

### Observações anteriores

- Android reconheceu a conexão cabeada com o nome “Smartlink technology USB 2.0 Device”.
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

1. Registrar VID/PID, interfaces USB e endpoints do dispositivo.
2. Ler e interpretar os descritores USB completos, especialmente os descritores de classe associados à interface 6.
3. Confirmar se há descritores MIDI Streaming e mapear os cabos/jacks e endpoints.
4. Se confirmado, implementar uma etapa de observação/captura estritamente passiva ou uma consulta de identificação documentada e não destrutiva.
5. Comparar capturas com as implementações públicas.
6. Documentar divergências e revisão/modelo do hardware.
7. Validar leitura repetida e consistência dos dados.
8. Criar backup, calcular hash e verificar restauração apenas em procedimento seguro.
9. Habilitar escrita de parâmetros somente após confirmação independente e leitura de retorno.

## Segurança

Até a confirmação dos descritores e do protocolo, não enviar dados aos endpoints, não enviar SysEx desconhecido e não executar comandos de gravação, apagamento, atualização de firmware ou escrita de memória. A permissão USB concedida apenas autoriza o aplicativo a solicitar acesso; não valida o protocolo nem torna qualquer transmissão segura.

## Compatibilidade e licenças

Antes de reutilizar código, verificar licença, autoria, dependências e obrigações de distribuição de cada repositório. Este projeto deve manter implementação e documentação próprias quando necessário.
