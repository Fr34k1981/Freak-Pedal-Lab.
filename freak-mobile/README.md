# Freak Mobile — Android

Aplicativo Android do Freak Pedal Lab para o perfil M-VAVE/Cuvave Cube Baby padrão.

## Marco 0.8.0

A interface está organizada em páginas conectadas por um estado compartilhado de timbre:
- **PEDAL:** visão geral dos controles e blocos físicos.
- **AMPLIFICADORES:** nove modelos TYPE de fábrica, com GAIN e TONE.
- **EFEITOS:** Chorus/Phaser, Delay e Reverb.
- **IR CAB:** posição desligada e oito gabinetes de fábrica.
- **PRESETS:** cenas locais A/B/C e biblioteca de timbres.
- **USB / AJUSTES:** diagnóstico e leitura passiva.

A lista de modelos, os limites de parâmetros e a arquitetura do produto estão em [docs/product-architecture-v0.8.md](../../docs/product-architecture-v0.8.md).

## Limite técnico desta versão

As páginas compartilham parâmetros locais no celular; ainda não escrevem no hardware. A seleção de preamp, modulação, delay, reverb e IR é uma representação local para montar timbres e preparar presets. A importação WAV, backup e gravação de IR, leitura/escrita de banco e comunicação USB-MIDI serão habilitados apenas depois de validar a sessão e o protocolo na Cube Baby deste projeto.

## Segurança

- Identificação USB e leitura de descritores permanecem passivas.
- Não enviar comandos desconhecidos.
- Não escrever memória, substituir IR ou atualizar firmware sem backup, confirmação explícita e verificação de retorno.
- O firmware original deve ser preservado.

## Compilação

O GitHub Actions compila APK debug com JDK 17, Android SDK 35 e Gradle 8.9. O artefato da versão 0.8.0 chama-se `Freak-Pedal-Lab-Mobile-v0.8.0`.
