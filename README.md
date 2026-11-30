# UniTime

UniTime is a Linux CLI APK decoder and project reconstruction tool. It transforms an Android APK into an organized, project-like directory ready for inspection and future AI analysis.

## Requirements

- Java 17+ (JRE/JDK)
- Apktool (mandatory, on PATH or configured)
- JADX (optional, for Java decompilation)
- aapt2 (optional, for enhanced metadata/name derivation)

## Build

```bash
./gradlew shadowJar
```

Produces `build/libs/unitime.jar`.

## Usage

```bash
unitime /path/to/application.apk
```

Or with Java:

```bash
java -jar build/libs/unitime.jar /path/to/application.apk
```

Common options:

```bash
unitime inspect app.apk
unitime --no-source app.apk
unitime --no-smali app.apk
unitime --no-native app.apk
unitime --threads 1 app.apk
unitime --force --yes app.apk
unitime --resume app.apk
unitime --version
unitime --help
```

## Output Structure

See planning document; reconstructed project contains `original/`, `manifest/`, `source/java/`, `smali/`, `resources/res/`, `assets/`, `dex/`, `native/lib/`, `metadata/`, `analysis/`, `reports/`, and `project.json`.

## Exit Codes

| Code | Meaning |
|---|---|
| 0 | Success |
| 1 | General error |
| 2 | CLI usage error |
| 3 | Invalid APK |
| 4 | Missing mandatory dependency |
| 5 | I/O or permission error |
| 6 | Partial reconstruction |
| 7 | Interrupted |

## Limitations

- Decompiled Java source is an approximation, not original source.
- Native libraries are not disassembled.
- AI integration is not implemented; only AI-ready indices are generated.
- Resume is stage-level and best-effort.

## Security

UniTime treats APKs as untrusted. It does not execute extracted content. Extraction is protected against path traversal and decompression bombs.

## License

TBD.
