# NemoRep

App de academia para **Wear OS / Galaxy Watch**: contador automático de repetições via acelerômetro, contagem de séries por exercício, cronômetro total do treino, frequência cardíaca em tempo real e sincronização com o app companheiro Android.

Baseado em [GymNemo](https://github.com/jmcaamanog/GymNemo) (MIT).

## Funcionalidades

- Contador de reps automático (acelerômetro) com ajuste manual `+/-`
- Número de série reseta automaticamente ao trocar de exercício
- Timer de descanso com vibração ao atingir a meta
- FC ao vivo (sensor do relógio) — média/máx salvas por sessão
- Tempo total treinado por dia
- App companheiro para Android com histórico, estatísticas e exportação CSV

## Build

Requer JDK 17 e Android SDK (compileSdk 36.1).

```bash
echo "sdk.dir=/caminho/para/Android/Sdk" > local.properties
./gradlew :app:assembleDebug      # APK do relógio
./gradlew :mobile:assembleDebug   # APK do celular
```

## Instalação no relógio (Wi-Fi debugging)

```bash
adb pair IP_DO_RELOGIO:PORTA_PAREAMENTO
adb connect IP_DO_RELOGIO:PORTA_CONEXAO
adb install app/build/outputs/apk/debug/app-debug.apk
```
