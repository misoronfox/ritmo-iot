# Ritmo IoT — App Android

App de un **juego de ritmo controlado por Bluetooth Classic (SPP + HC-05)**,
desarrollada para el proyecto de *Aplicaciones Móviles para IoT* (TI3V42).

El celular es el **centro del sistema**: mantiene **dos sesiones SPP en paralelo** —
una al HC-05 de **Arduino A** (tablero de luces: pista y puntaje) y otra al HC-05
de **Arduino B** (mando con sensor IR, LEDs de feedback y buzzer) — y **reenvía las
tramas entre ambos**. Así un solo teléfono integra dos dispositivos IoT sin ningún
cambio de cableado.

```
sensor IR (D2 de B) ──H──▶ B ──▶ [App: relay] ──▶ A ──▶ pista/puntaje
                              ◀──S/E/L/Z/T/W── A ──▶ [App: relay] ──▶ B (LEDs/buzzer)
```

## Características

- **Doble enlace Bluetooth Classic**: paneles independientes para Arduino A y B,
  MACs recordadas por separado (`mac_a`, `mac_b`), reconexión automática con backoff.
- **Protocolo binario por trama** con CRC-8: `$<seq>,<CMD>,<VAL>*<CRC8>\n` a
  9600 baud (especificación y vectores de prueba en `../firmware/protocolo.md`).
- **Autenticación local**: usuarios en Room con hash PBKDF2 (SHA-256/SHA-1,
  120 000 iteraciones) y bloqueo de 60 s tras 5 fallos.
- **Historial y sincronización**: eventos de partida en Room → exportación NDJSON
  a `getExternalFilesDir("sync")` (listo para subir a Firestore si se desea).
- **Latidos (`K`) en ambos sentidos** y *watchdog*: la app corta un enlace sin
  tramas en 4 s; el Arduino B avisa localmente si no recibe nada en 12 s.
- **Sin dependencias externas de arquitectura**: sin DI ni ViewModels; capas
  `core` (protocolo) · `data` (Room/repositorios) · `bt` (enlace SPP) · `ui` (Compose).

## Pantallas

| Pantalla | Qué hace |
|---|---|
| **Login** | Crear cuenta / entrar (Room + PBKDF2) |
| **Conectar** | Dos paneles: Arduino A y Arduino B, estado de cada enlace |
| **Control** | Estado del juego en vivo, botones *Intento (H)* / *Reiniciar (R)* / *Estado (V)*, gestos del sensor de B |
| **Historial** | Eventos de partida + botón *Sincronizar* (exporta NDJSON) |
| **Acerca de** | Versión, protocolo y créditos del proyecto |

## Requisitos

- Android Studio (AGP 8.1.4) + **JDK 17**
- SDK Android 34 (minSdk 24)
- **Teléfono Android real** con Bluetooth (el emulador no soporta SPP)
- Hardware: 2× Arduino UNO, 2× HC-05 (emparejados, PIN `1234`/`0000`), sensor IR,
  LEDs y buzzer — ver `../guia.html` para el cableado

## Compilar

```bash
# desde esta carpeta
./gradlew assembleDebug      # Windows: gradlew.bat assembleDebug
./gradlew testDebugUnitTest  # tests del protocolo (ProtocolTest)
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Uso

1. Emparejar **los dos** HC-05 en Ajustes de Android (PIN `1234` o `0000`).
2. Ambos HC-05 deben estar en **esclavo**: `AT+ROLE=0` (el de B, si fue maestro,
   se cambia con el puente AT — ver `../guia.html`).
3. Abrir la app → crear cuenta → pestaña **Conectar** → elegir el HC-05 en cada
   panel (quedan guardados).
4. Pestaña **Control**: pasar la mano por el sensor de B debe mover la pista de A
   y actualizar puntaje/LEDs en tiempo real.

> **Nota:** este repositorio contiene **solo la app Android**. El firmware de los
> dos Arduino (`arduino_A_tablero`, `arduino_B_mando`), la especificación del
> protocolo, la guía de cableado (`guia.html`) y la planificación (`PLAN.md`)
> viven en el proyecto padre junto a esta carpeta.

## Estructura

```
android/
├── app/src/main/java/cl/ti3v42/ritmo/
│   ├── RitmoApp.kt          # Application: db, auth, btA, btB, game
│   ├── MainActivity.kt
│   ├── core/Protocol.kt     # encode/decode + CRC-8 (tests en src/test)
│   ├── bt/BtLink.kt         # enlace SPP: conexión, lector, watchdog, backoff
│   ├── data/                # Room (Db), AuthRepository, GameRepository (relay)
│   └── ui/                  # pantallas Compose + Nav
├── app/src/test/            # ProtocolTest (vectores CRC del protocolo v2)
└── gradle/ wrapper Gradle 8.5
```
