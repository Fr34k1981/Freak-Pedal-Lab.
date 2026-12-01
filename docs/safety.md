# Segurança e política de testes

## Regra principal

Preservar a pedaleira tem prioridade sobre acelerar o desenvolvimento. Durante a fase inicial, o projeto deve operar em modo de diagnóstico e leitura validada.

## Não executar nesta fase

- Apagar bancos ou memória.
- Enviar comandos de escrita sem validação.
- Gravar firmware ou bootloader.
- Enviar IR ou sobrescrever slots.
- Testar comandos desconhecidos ou sequências copiadas sem entender seus efeitos.

## Antes de qualquer escrita futura

- Confirmar modelo e revisão de hardware.
- Documentar o comando e a resposta esperada.
- Obter backup completo por método validado.
- Verificar integridade do backup e possibilidade real de recuperação.
- Exigir confirmação explícita do usuário para cada operação.
- Ler novamente os dados depois da escrita e comparar o resultado.

## Relato de testes

Cada teste deve registrar:
- Data e versão do aplicativo.
- Modelo/identificação observada.
- Sistema operacional e conexão utilizada.
- Operação realizada.
- Resposta observada.
- Resultado: aprovado, falhou ou inconclusivo.
- Risco conhecido e evidências disponíveis.

Nunca marcar uma operação como bem-sucedida apenas porque a interface mudou. É necessária confirmação do dispositivo.
