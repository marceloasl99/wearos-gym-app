<div align="center">

<img src="docs/app-icon.png" alt="Gym Control Logo" width="132" />

# Gym Control

### Contador automático de repetições, descanso e batimento cardíaco no pulso — Galaxy Watch 9 44mm (Wear OS)

**Iniciar treino • Reps automáticas pelo movimento • Pausa e reinício de série • Descanso com meta • Batimento cardíaco • Histórico**

[![Platform](https://img.shields.io/badge/plataforma-Wear%20OS-39FF14?style=flat-square&labelColor=0A0D12)]()
[![Language](https://img.shields.io/badge/linguagem-Kotlin-7F52FF?style=flat-square&labelColor=0A0D12)]()
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&labelColor=0A0D12)]()
[![Version](https://img.shields.io/badge/versão-v2-00E5FF?style=flat-square&labelColor=0A0D12)](https://github.com/marceloasl99/wearos-gym-app/releases/latest)
[![License](https://img.shields.io/badge/licença-MIT-lightgrey?style=flat-square&labelColor=0A0D12)](LICENSE)

<br />

### ⬇️ [Baixar APK v2 (GitHub Releases)](https://github.com/marceloasl99/wearos-gym-app/releases/latest)

*Compilado automaticamente pelo GitHub Actions (`gym-control-wearos-v2.apk`)*

</div>

---

## Sobre o app

**Gym Control** é um app para o relógio, pensado para funcionar **sozinho, sem celular**. Você toca em **INICIAR TREINO**, faz as séries e o relógio conta as repetições pelo movimento do braço. Entre as séries, ele mostra o tempo de descanso.

Não há exercício, meta de séries ou de reps para configurar. As séries são livres: você encerra uma e inicia a próxima quando quiser.

> Baseado no projeto [GymNemo](https://github.com/jmcaamanog/GymNemo) (Licença MIT).

---

## Telas (v2)

![Telas do Gym Control v2](docs/mockup-novo-app-v2.png)

> **Simulação do layout**, não captura de tela do relógio. Substitua por capturas reais quando tiver o app instalado.

---

## Como usar

1. **INICIAR TREINO** — começa a série 1 e liga a contagem automática de reps e o batimento.
2. **Série** — o número grande são as reps detectadas. Use **−** / **+** para corrigir.
   - Se ficar **8 segundos** sem nenhum movimento (depois de pelo menos uma rep), a série termina sozinha e o relógio vibra.
   - **ENCERRAR SÉRIE** termina a série na hora.
3. **Descanso** — cronômetro subindo, com a meta de descanso (padrão 01:30, ajustável em ±15s). Ao atingir a meta, o relógio vibra e o tempo fica verde.
   - **INICIAR PRÓXIMA** começa a série seguinte.
   - **VOLTAR À SÉRIE** desfaz o fim da série e retoma de onde parou (útil se ela terminou por engano).
4. **PAUSA / RETOMAR** — congela a contagem e os cronômetros (ex.: ir ao banheiro). Funciona na série e no descanso.
5. **REINICIAR** — zera as reps e o tempo da série atual.
6. **Histórico** — a faixa `Hist: 12 · 10 · 9 ›` mostra as últimas séries. Toque nela para ver o histórico completo (reps, duração, batimento médio e descanso de cada série).
7. **Encerrar treino** — pede confirmação (dois toques) e mostra um resumo com total de séries, reps e tempo.

### Auto-início da série (opcional)

Fica **desligado** por padrão. Quando ligado, o sensor é armado 15 segundos depois do início do descanso e a próxima série começa sozinha ao detectar 3 reps. Pode contar movimentos parecidos com reps; por isso fica desligado até você testar no seu treino.

---

## Recursos

| Recurso | Descrição |
| :--- | :--- |
| 🔢 **Contador automático de reps** | `TYPE_LINEAR_ACCELERATION` (gravidade já removida pelo sensor), com filtro passa-baixa EMA, histerese e período refratário de `700ms`. Sem o acelerômetro linear, usa o acelerômetro bruto com linha de base. |
| ❤️ **Batimento cardíaco** | Mostra o BPM ao vivo durante a série e o descanso, e calcula a média de cada série no histórico. Pede a permissão de sensores corporais na primeira vez. |
| ⏸️ **Pausa, reinício e correção** | Pausa na série e no descanso, reinício da série atual e ajuste manual das reps. |
| ⏱️ **Descanso com meta** | Cronômetro de descanso com meta ajustável (±15s) e alerta de vibração ao atingi-la. |
| 📜 **Histórico** | Faixa com as últimas séries na tela e histórico completo ao toque. |
| 📳 **Vibração** | Ao atingir a meta de descanso, ao encerrar uma série sozinha e ao iniciar a próxima com auto-início. |
| 🌙 **Tela ligada só na série** | `FLAG_KEEP_SCREEN_ON` ativo apenas durante a série em andamento, para economizar bateria. |

---

## Como baixar e instalar no Galaxy Watch 9 44mm

### 1. Baixar o `.apk`
1. Acesse a página de **[Releases](https://github.com/marceloasl99/wearos-gym-app/releases/latest)** e baixe **`gym-control-wearos-v2.apk`**.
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
adb install gym-control-wearos-v2.apk
```

> **Dica:** Na primeira vez que tocar em **INICIAR TREINO**, aceite a permissão de **Sensores corporais**. Sem ela o app ainda conta as reps, mas não mostra o batimento.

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
│       ├── presentation/             # WorkoutActivity: telas (início, série, descanso, histórico, resumo)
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
- [x] Histórico de séries e resumo do treino
- [x] Build automático de APK via GitHub Actions + Releases
- [ ] Salvar o histórico do treino no relógio (hoje fica só na memória)
- [ ] Calibrar a sensibilidade do contador por teste real no relógio

## Licença

MIT — veja [LICENSE](LICENSE). Baseado em GymNemo por jmcaamanog.
