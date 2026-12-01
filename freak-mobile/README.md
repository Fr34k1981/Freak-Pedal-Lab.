# Freak Mobile — Android

Primeiro esqueleto do aplicativo Android do Freak Pedal Lab.

## Marco 0.1.0

Esta versão implementa somente inventário passivo dos dispositivos USB visíveis ao Android:
- nome, VID/PID, fabricante e produto quando fornecidos pelo dispositivo;
- número e descritores básicos das interfaces;
- tipo, direção e endereço dos endpoints;
- solicitação da permissão USB do Android.

A indicação de uma interface USB Audio/MIDI é apenas heurística baseada nos descritores. **Não comprova comunicação MIDI funcional.**

## Segurança

O aplicativo não abre endpoints, não envia mensagens MIDI/SysEx, não lê/escreve memória e não atualiza firmware.

## Compilação

Requisitos sugeridos para este scaffold:
- Android Studio com suporte a Kotlin;
- JDK 17;
- Android SDK Platform 35;
- Android Gradle Plugin 8.7.3.

Abra a pasta `freak-mobile` no Android Studio e aguarde a sincronização do Gradle. Este repositório ainda não inclui Gradle Wrapper nem APK pronto.

## Próximo teste físico

Conectar a Cube Baby por USB-OTG, conceder a permissão solicitada e comparar VID/PID, interfaces e endpoints com a documentação e capturas do projeto. Não interpretar uma interface detectada como confirmação de que comandos MIDI funcionam.

## APK automático pelo GitHub Actions

O repositório contém um workflow em `.github/workflows/android-build.yml`. Ele tenta compilar um APK de depuração quando há alterações em `freak-mobile/` ou quando o workflow é iniciado manualmente.

Para consultar o resultado pelo celular:
1. Abra a aba **Actions** do repositório.
2. Entre em **Build Freak Mobile**.
3. Abra a execução mais recente.
4. Se o build terminar com sucesso, baixe o artefato **freak-mobile-debug**.

O APK ainda não foi compilado nem testado neste marco. A automação foi adicionada, mas só poderemos confirmar a compilação depois que o GitHub executar o workflow. APK de depuração não é versão final de distribuição.
