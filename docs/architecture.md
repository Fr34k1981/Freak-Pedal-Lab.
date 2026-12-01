# Arquitetura inicial

## Princípios

- Separar interface, protocolo e acesso físico ao dispositivo.
- Começar por operações passivas/de leitura.
- Não presumir compatibilidade entre Cube Baby, Cube Baby AC e outros produtos M-VAVE.
- Registrar cada comportamento como **observado**, **inferido** ou **a validar**.
- Manter operações de escrita bloqueadas até haver backup verificável.

## Componentes

### Freak Core
Responsável por identificar o dispositivo, encapsular USB-MIDI/SysEx, validar mensagens e converter dados em parâmetros tipados. Não deve conter lógica de interface.

### Freak Mobile
Aplicativo Android com USB Host/OTG. Solicita permissão USB, identifica interfaces e endpoints e apresenta estado de conexão. A interface não deve simular sucesso quando o dispositivo não confirmou uma operação.

### Freak Studio
Aplicativo Windows para diagnóstico, edição e gestão de presets, reutilizando as regras do Freak Core.

### Freak Presets
Formato de arquivo documentado para exportação/importação, com versão, identificação do modelo, dados originais e validação de integridade.

### Freak IR Lab
Ferramentas isoladas para inventário e backup de IR. Upload somente após validação específica do modelo e do procedimento de recuperação.

### Freak Firmware Lab
Área de pesquisa documental. Atualização de firmware fica fora do escopo operacional até existir imagem legítima, compatibilidade confirmada e método de recuperação testado.

## Fluxo de dados

1. Aplicativo solicita acesso USB.
2. Core identifica VID/PID, interfaces e endpoints.
3. Core realiza apenas identificação/leitura validada.
4. Resposta é validada e apresentada na interface.
5. Backup é exportado e verificado.
6. Escrita futura exigirá ação explícita, confirmação do modelo e leitura de retorno.

## Estado

Esta arquitetura é uma proposta inicial. Os detalhes de transporte e protocolo ainda precisam ser confirmados no hardware específico.
