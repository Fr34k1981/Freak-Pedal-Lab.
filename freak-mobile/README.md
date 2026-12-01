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
