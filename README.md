# Kagiri

Clean-room Android manga and light-novel reader by Ranarth.

## Modules
- `:app` — Android application (`lite` and `kagiri` flavors, `minSdk 31`, Java 17)
- `:source-api` — External source contract module (stub in Stage 1)
- `:kagiri-vision` — On-device vision engine module, included in the `kagiri` flavor only (stub in Stage 1)

## Build
```bash
./gradlew assembleLiteDebug
./gradlew assembleKagiriDebug
```

Optional ABI splits (`arm64-v8a` + universal):
```bash
./gradlew assembleKagiriDebug -PabiSplits=true
```
