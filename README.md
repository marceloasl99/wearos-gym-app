<div align="center">

<img src="docs/app-icon.png" alt="Gym Control Logo" width="132" />

# Gym Control

### Contador automático de repetições, descanso e batimento cardíaco no pulso — Galaxy Watch 9 44mm (Wear OS)

**Iniciar treino • Reps automáticas pelo movimento • Pausa e reinício de série • Descanso com meta • Batimento cardíaco • Histórico**

[![Platform](https://img.shields.io/badge/plataforma-Wear%20OS-39FF14?style=flat-square&labelColor=0A0D12)]()
[![Language](https://img.shields.io/badge/linguagem-Kotlin-7F52FF?style=flat-square&labelColor=0A0D12)]()
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&labelColor=0A0D12)]()
[![Version](https://img.shields.io/badge/versão-v2.1-00E5FF?style=flat-square&labelColor=0A0D12)](https://github.com/marceloasl99/wearos-gym-app/releases/latest)
[![License](https://img.shields.io/badge/licença-MIT-lightgrey?style=flat-square&labelColor=0A0D12)](LICENSE)

<br />

### ⬇️ [Baixar APK v2.1 (GitHub Releases)](https://github.com/marceloasl99/wearos-gym-app/releases/latest)

*Compilado automaticamente pelo GitHub Actions (`gym-control-wearos-v2.1.apk`)*

</div>

---

## Sobre o app

**Gym Control** é um app para o relógio, pensado para funcionar **sozinho, sem celular**. Você toca em **INICIAR TREINO**, faz as séries e o relógio conta as repetições pelo movimento do braço. Entre as séries, ele mostra o tempo de descanso.

Não há exercício, meta de séries ou de reps para configurar. As séries são livres: você encerra uma e inicia a próxima quando quiser.

> Baseado no projeto [GymNemo](https://github.com/jmcaamanog/GymNemo) (Licença MIT).

---

## Telas

![Telas do Gym Control](docs/telas-v2.1.png)

> Capturas reais do app em um emulador Wear OS redondo.

---

## Como usar

Toque em **INICIAR TREINO**. O relógio conta as repetições pelo movimento do braço e, ao terminar a série, começa a contar o descanso.

Durante o treino, arraste o dedo a partir da tela central:

| Gesto | Tela | O que mostra |
| :---: | :--- | :--- |
| → direita | **Saúde** | Batimento agora, mínimo, médio e máximo, gráfico recente e recuperação no descanso |
| ↓ baixo | **Séries** | Total de exercícios, séries e reps, com os detalhes de cada série |
| ↑ cima | **Tempo** | Tempo de treino, em série, em descanso, descanso médio e meta de descanso (±15s) |
| ← esquerda | **Opções** | Reiniciar série ou voltar à série, novo exercício, auto-início e encerrar treino |

**Na série**
- **−** / **+** corrigem a contagem.
- O botão redondo pausa e retoma.
- **FIM DA SÉRIE** encerra na hora. Com 8 segundos sem repetição, a série encerra sozinha, e esses segundos contam como descanso.

**No descanso**
- **PRÓXIMA SÉRIE** começa a série seguinte na hora, sem esperar a meta.
- **NOVO EXERCÍCIO** marca a próxima série como de outro exercício. Os exercícios são só numerados, sem nome.
- O anel na borda mostra quanto falta para a meta. Ao chegar nela, o relógio vibra.

**Outros**
- **Auto-início** (desligado por padrão): depois de 15 segundos de descanso, a próxima série começa sozinha ao detectar 3 reps.
- **Encerrar treino** pede confirmação e mostra o resumo.
- O botão voltar do relógio minimiza o app sem encerrar o treino.
- A tela fica ligada durante a série e no descanso até 1 minuto depois da meta.

> A contagem usa o movimento do pulso. Em exercícios em que o braço fica parado, como leg press, use o **+**.

---
## Como baixar e instalar no Galaxy Watch 9 44mm

### 1. Baixar o `.apk`
1. Acesse a página de **[Releases](https://github.com/marceloasl99/wearos-gym-app/releases/latest)** e baixe **`gym-control-wearos-v2.1.apk`**.
   - Também dá para baixar pela aba **[Actions](https://github.com/marceloasl99/wearos-gym-app/actions)** (artifact `gym-control-wearos-apk`).

### 2. Ativar a Depuração sem Fio no relógio
1. No Galaxy Watch, abra **Configurações → Sobre o relógio → Informações do software**.
2. Toque **7 vezes** em **Versão do software** para liberar as *Opções do desenvolvedor*.
3. Volte em **Configurações → Opções do desenvolvedor**.
4. Ative **Depuração ADB** e depois **Depuração sem fio** (conectado no mesmo Wi-Fi do PC).
5. Toque em **Parear novo dispositivo** e anote o `IP:PORTA_PAREAMENTO` e o código de 6 dígitos.

### 3. Instalar via ADB (no PC)
```bash
# Parear (primeira vez)
adb pair IP_DO_RELOGIO:PORTA_PAREAMENTO

# Conectar (use a porta principal exibida em "Depuração sem fio", diferente da porta de pareamento!)
adb connect IP_DO_RELOGIO:PORTA_CONEXAO

# Instalar o APK
adb install gym-control-wearos-v2.1.apk
```

> **Dica:** Na primeira vez que tocar em **INICIAR TREINO**, aceite a permissão de **batimento cardíaco**. Sem ela o app ainda conta as reps, mas não mostra o batimento.

---

## Como compilar localmente

### Pré-requisitos
- JDK 17+ (o workflow usa JDK 21)
- Android SDK com `platforms;android-36.1` e `build-tools;36.0.0`

```bash
echo "sdk.dir=/caminho/para/Android/Sdk" > local.properties

./gradlew :app:assembleDebug      # APK do relógio
```

---

## Estrutura do Projeto

```text
├── .github/workflows/build-apk.yml   # Build do APK e publicação no Releases
├── app/                              # App Wear OS (Galaxy Watch)
│   └── src/main/java/com/jmcaamanog/gymnemo/
│       ├── presentation/             # WorkoutActivity (telas e gestos) e RoundUi (componentes para tela redonda)
│       ├── sensor/                   # RepCounter (reps) e HeartRateMonitor (BPM)
│       └── viewmodel/                # TrainingViewModel: estado do treino, séries e descanso
├── docs/                             # Logo e imagens do projeto
└── gradle/                           # Versões de dependências e wrapper do Gradle
```

---

## Roadmap

- [x] Contagem automática de reps com correção manual
- [x] Batimento cardíaco ao vivo e média por série
- [x] Pausa, reinício de série e voltar à série
- [x] Descanso com meta e vibração
- [x] Histórico de séries por exercício e resumo do treino
- [x] Telas de saúde e de tempos por gestos
- [x] Build automático de APK via GitHub Actions + Releases
- [ ] Salvar o histórico do treino no relógio (hoje fica só na memória)
- [ ] Calibrar a sensibilidade do contador por teste real no relógio

## Licença

MIT — veja [LICENSE](LICENSE). Baseado em GymNemo por jmcaamanog.
