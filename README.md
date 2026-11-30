# UniTime

UniTime is a Linux CLI APK decoder and project reconstruction tool. It transforms an Android APK into an organized, project-like directory ready for inspection and future AI analysis.

## Requirements

- Java 17+ (JRE/JDK)
- Apktool (mandatory, on PATH or configured)
- JADX (optional, for Java decompilation)
- aapt2 (optional, for enhanced metadata/name derivation)
- Linux with a display server (only for the minimal GUI)

## Build

```bash
./gradlew shadowJar
```

Produces `build/libs/unitime.jar`.

## Usage

```bash
java -jar build/libs/unitime.jar --version
java -jar build/libs/unitime.jar /path/to/app.apk
```

Or use the `unitime` launcher script in the repository root (requires Java on PATH).

### Commands

| Command | Syntax | Purpose |
|---|---|---|
| (default) | `unitime <apk>` | Decode APK (same as `decode`) |
| `decode` | `unitime decode <apk> [options]` | Full reconstruction |
| `inspect` | `unitime inspect <apk>` | Print APK metadata without reconstruction |
| `info` | `unitime info <apk>` | Alias for inspect |
| `analyze` | `unitime analyze <apk>` | Run decode |
| `compare` | `unitime compare <old.apk> <new.apk>` | Compare two APKs |
| `search` | `unitime search <project-dir> <keyword>` | Search indices |
| `version` | `unitime version` | Print version |
| `help` | `unitime help` | Print help |

### Decode Options

| Option | Description |
|---|---|
| `-o, --output <dir>` | Output root directory (default: cwd) |
| `--name <name>` | Override output directory name |
| `--force` | Overwrite existing output directory |
| `--yes` | Skip confirmation prompts |
| `--resume` | Resume interrupted reconstruction |
| `--keep-raw` / `--no-keep-raw` | Keep byte-for-byte extracted entries (default: keep) |
| `--no-source` | Skip Java decompilation |
| `--no-smali` | Skip Smali reconstruction |
| `--no-native` | Skip native library extraction |
| `--threads <n>` | Parallelism (default: 1) |
| `--max-size <bytes>` | Max APK size (default: 2 GB) |
| `--temp-dir <dir>` | Temp directory override |
| `--config <file>` | Config file path |
| `-v, --verbose` | Verbose logging |
| `-q, --quiet` | Only errors + final summary |
| `--json-log` | Emit structured JSON log events |
| `--version` | Print version |
| `-h, --help` | Help |

### Search Options

| Option | Description |
|---|---|
| `--case-sensitive` | Case-sensitive search |

### Exit Codes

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

## Output Structure

Each run creates `<output>/<name>/` with:

```
project.json
original/ (APK + extracted/)
manifest/AndroidManifest.xml
source/java/ (JADX)
smali/<dex>/
resources/res/
assets/
dex/
native/lib/<abi>/
metadata/ (apk, manifest, checksums, tool_versions, native_libraries, reconstruction, analysis_availability)
analysis/ (file_index, class_index, method_index, field_index, package_hierarchy, resource_index, dex_mapping, class_relationships, method_references, field_references, call_graph, unresolved_references, strings, security, dependency, resource_relationships, network_security, ai_context)
reports/ (reconstruction_report.md, warnings.log)
.unitime/state.json
```

## Resume

Use `--resume` to continue an interrupted run. UniTime reads `.unitime/state.json` and skips completed stages.

## Limitations

- Decompiled Java source is an approximation, not original source.
- Native libraries are not disassembled.
- AI integration is not implemented; only AI-ready indices are generated.
- GUI is minimal (read-only viewer).
- `--json-log` emits one JSON object per log event when enabled.

## License

TBD.