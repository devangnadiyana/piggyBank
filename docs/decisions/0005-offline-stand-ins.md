# 0005. Every outside service has an offline stand-in

## Decision

Each outside service sits behind an interface with two versions: the real one and an offline stand-in.

| Interface | Real | Offline stand-in |
|---|---|---|
| `ReceiptReader` | Anthropic, reading the photo | `SampleReceiptReader`: every photo is the same small Tesco shop |
| `LlmClient` | Anthropic Messages API | `ScriptedLlmClient`: fixed rules that still call the tools |
| `PushNotifier` | Expo push service | `LoggingPushNotifier`: writes the notification to the log |

`piggybank.offline=true` (the default) picks the stand-ins.

## Why

- Anyone can clone the project and run it, and the whole test suite, with no keys and no cost.
- Tests give the same result every time, because nothing depends on a model's wording or a network.
- The real versions are still tested: each one is pointed at a small local HTTP server that plays the part of Anthropic or Expo, so the exact requests and the handling of errors are checked.

## Cost

Two versions of three classes to keep in step. The interfaces are small, so this is cheap.
