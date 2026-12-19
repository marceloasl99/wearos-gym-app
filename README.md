<div align="center">

<img src="docs/app-icon.png" alt="Gym Control Logo" width="132" />

# Gym Control

### Seu companheiro de academia no pulso — otimizado para Galaxy Watch 9 44mm (Wear OS)

**Contador automático de reps • Metas de séries e reps • Timer de descanso • FC em tempo real • Zonas cardíacas • Dashboard de saúde**

[![Platform](https://img.shields.io/badge/plataforma-Wear%20OS%20%7C%20Android-39FF14?style=flat-square&labelColor=0A0D12)]()
[![Watch](https://img.shields.io/badge/otimizado-Galaxy%20Watch%209%2044mm-00E5FF?style=flat-square&labelColor=0A0D12)]()
[![Language](https://img.shields.io/badge/linguagem-Kotlin-7F52FF?style=flat-square&labelColor=0A0D12)]()
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?style=flat-square&labelColor=0A0D12)]()
[![Version](https://img.shields.io/badge/versão-v1.2.0-00E5FF?style=flat-square&labelColor=0A0D12)](https://github.com/marceloasl99/wearos-gym-app/releases/latest)
[![License](https://img.shields.io/badge/licença-MIT-lightgrey?style=flat-square&labelColor=0A0D12)](LICENSE)

<br />

### ⬇️ [Baixar APK v1.2.0 (GitHub Releases)](https://github.com/marceloasl99/wearos-gym-app/releases/latest)

*Compilado automaticamente pelo GitHub Actions (`gym-control-wearos-v1.2.apk`)*

</div>

---

## Sobre o app

**Gym Control** é um app *smartwatch-first* para treinos de musculação e cardio no Wear OS — pensado para funcionar **100% no relógio, sem precisar do celular na academia**.

Defina sua meta de séries e repetições, deixe o relógio contar suas reps automaticamente via acelerômetro linear, acompanhe o descanso com vibrações dedicadas e deslize para o dashboard de saúde com frequência cardíaca ao vivo, zona cardíaca estimada e resumo semanal.

> Baseado no projeto [GymNemo](https://github.com/jmcaamanog/GymNemo) (Licença MIT).

---

## Prévia das Telas (Exemplos v1.2)

| Setup (Séries × Reps) | Treino Ativo | Descanso | Dashboard de Saúde | Resumo do Treino | Tile do Relógio |
| :---: | :---: | :---: | :---: | :---: | :---: |
| ![Setup](docs/screenshots/setup.png) | ![Treino](docs/screenshots/workout.png) | ![Descanso](docs/screenshots/rest.png) | ![Saúde](docs/screenshots/health.png) | ![Resumo](docs/screenshots/summary.png) | ![Tile](docs/tile-preview.png) |

> *Imagens ilustrativas das telas no formato redondo 44mm em português (PT-BR).*

---

## Funcionalidades

| Recurso | Descrição |
| :--- | :--- |
| 🏋️ **Metas por exercício** | Configure séries e repetições (ex.: `4x12`). O app salva e lembra sua meta automaticamente na próxima sessão. |
| 🔢 **Contador automático de reps** | Usa `TYPE_LINEAR_ACCELERATION` (gravidade já removida pelo IMU) com filtro passa-baixa EMA, histerese e período refratário de `700ms`. |
| 🎛️ **Sensibilidade ajustável** | Alterne entre `BAIXA`, `MÉDIA` e `ALTA` direto no dashboard de saúde conforme o tipo de exercício. |
| ⏱️ **Descanso adaptativo + ajuste rápido** | Tempo sugerido por faixa de reps (força 120s / hipertrofia 90s / resistência 60s), com botões `-15s` / `+15s` na hora. |
| 📳 **Feedback háptico Galaxy Watch** | Padrões de vibração distintos para coroa/bezel, contagem regressiva, início da série, meta de reps atingida e triplo alerta no fim do descanso. |
| 🔄 **Bezel / Coroa giratória** | Role a lista de exercícios, o dashboard de saúde e ajuste carga/reps girando a coroa ou bezel capacitivo. |
| ❤️ **FC ao vivo & Zonas (Z1–Z5)** | Leitura de BPM em tempo real com classificação de zona pela fórmula de Tanaka (`208 - 0.7 × idade`). |
| 🔥 **Calorias por FC (Keytel)** | Quando há leitura de FC (`≥ 50 bpm`), calcula calorias pela fórmula de Keytel usando idade, sexo e peso; caso contrário usa fallback MET. |
| 🩺 **Dashboard de saúde** | Tempo de hoje, treino em curso, FC atual, zona cardíaca, sessões/kcal/reps/FC média e máxima da semana. |
| 🗣️ **Exercícios por voz** | Adicione exercícios personalizados falando em português (`pt-BR`). |
| 🏆 **Recordes pessoais (PR)** | Detecta e celebra novos PRs com confete durante o descanso e consulta por exercício. |
| 🧩 **Tile & Complicação** | Acesso rápido ao treino e dashboard e visualização das calorias do dia direto no mostrador. |
| 🌙 **Modo Ambiente (AOD)** | Suporte a Always-On Display e `FLAG_KEEP_SCREEN_ON` dinâmico apenas durante o treino para economizar bateria. |
| 📱 **App Companion (opcional)** | Histórico, estatísticas, PRs e exportação CSV no celular via Wearable Data Layer. |

---

## O que há de novo na v1.2 (Galaxy Watch 9 44mm)

- **Novo logo customizado** escuro AMOLED (halter + onda de ECG em ciano e verde neon), aplicado em ícones adaptativos, mipmaps redondos, splash, app mobile e README.
- **Splash instantâneo (0,65s)** com animação suave do logo (removido o GIF antigo de 7s).
- **Indicador de páginas (`HorizontalPageIndicator`)** na tela inicial para sinalizar o Dashboard de Saúde.
- **Countdown ágil de 3 segundos** com toque para pular e anel maior (`156dp`).
- **Botões maiores para uso na academia**: `-`/`+` de repetições (`36dp`), steppers do setup (`38dp`), confirmação (`46dp`) e botão de pausa (`50dp`).
- **Edição rápida de reps** em 1 toque ao registrar o peso e destaque **`SALVAR (n)`** no descanso quando há reps contadas automaticamente.
- **Interface 100% em Português (PT-BR)** com nomes naturais de exercícios de academia brasileira (mantendo compatibilidade interna com dados existentes).

---

## Zonas de Frequência Cardíaca (Fórmula de Tanaka)

`FC máx = 208 − 0.7 × idade`

| Zona | Faixa | Classificação | Cor |
| :---: | :---: | :--- | :--- |
| **Z1** | `< 60%` | Leve | Azul claro |
| **Z2** | `60% – 69%` | Queima | Verde neon |
| **Z3** | `70% – 79%` | Aeróbico | Amarelo |
| **Z4** | `80% – 89%` | Intenso | Laranja |
| **Z5** | `≥ 90%` | Máximo | Magenta |

---

## Sensibilidade do Contador de Repetições

| Modo | Limiar | Rearme | Ideal para |
| :--- | :---: | :---: | :--- |
| **BAIXA** | `3.0` | `1.0` | Movimentos explosivos ou com balanço |
| **MÉDIA** | `2.2` | `0.7` | Musculação em geral *(padrão)* |
| **ALTA** | `1.5` | `0.5` | Exercícios lentos, isolados e controlados |

---

## Como baixar e instalar no Galaxy Watch 9 44mm

### 1. Baixar o `.apk`
1. Acesse a página de **[Releases](https://github.com/marceloasl99/wearos-gym-app/releases/latest)** e baixe o arquivo **`gym-control-wearos-v1.2.apk`**.
   - Você também pode baixar direto da aba **[Actions](https://github.com/marceloasl99/wearos-gym-app/actions)** (artifact `gym-control-wearos-apk`).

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
adb install gym-control-wearos-v1.2.apk
```

> **Dica:** Ao abrir o app pela primeira vez no relógio, permita o acesso aos **Sensores corporais** (para leitura de FC) e **Localização** (opcional, para corrida externa com GPS).

---

## Como compilar localmente

### Pré-requisitos
- JDK 17+
- Android SDK com `platforms;android-36.1` e `build-tools;36.0.0`

```bash
echo "sdk.dir=/caminho/para/Android/Sdk" > local.properties

./gradlew :app:assembleDebug      # APK do relógio (Wear OS)
./gradlew :mobile:assembleDebug   # APK companion do celular (opcional)
```

---

## Estrutura do Projeto

```text
├── .github/workflows/build-apk.yml   # Build automático do APK e publicação no Releases
├── app/                              # App Wear OS (Galaxy Watch)
│   └── src/main/java/com/jmcaamanog/gymnemo/
│       ├── complication/             # Complicação para mostrador
│       ├── data/                     # Room DB, DataStore e Repository
│       ├── presentation/             # MainActivity, navegação e tema
│       ├── sensor/                   # WorkoutSensorManager (reps + FC)
│       ├── tile/                     # Tile de acesso rápido
│       ├── ui/                       # Telas Compose Material 3 + componentes radiais
│       ├── util/                     # WatchHaptics (vibrações Galaxy Watch)
│       └── viewmodel/                # WorkoutViewModel e SettingsViewModel
├── docs/                             # Novo logo e screenshots de exemplo
└── mobile/                           # App companion Android (opcional)
```

---

## Roadmap

- [x] Sensibilidade ajustável do contador de reps
- [x] Suporte a bezel/coroa giratória e hápticos dedicados
- [x] Zonas de FC (Tanaka) e calorias por FC (Keytel)
- [x] Build automático de APK via GitHub Actions + Releases
- [ ] Início automático do descanso ao detectar fim da série
- [ ] Fichas e rotinas de treino salvas
- [ ] Integração com Health Connect

## Licença

MIT — veja [LICENSE](LICENSE). Baseado em GymNemo por jmcaamanog.
