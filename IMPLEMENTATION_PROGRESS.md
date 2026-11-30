# UniTime Implementation Progress

## Completed

- Phase 0–8 core implementation.
- Method index populated via JavaParser (class, method, constructor, params, return type).
- Native library extraction and metadata verified.
- Security tests for ZIP traversal, absolute paths, oversized entries.
- Resume flow verified (stage-level checkpoint).
- Signal handler for interruption (exit code 7).
- CLI, metadata, indices, reports.

## Tests

- Unit tests: SanitizerTest, ZipSafetyTest, ZipExtractionSecurityTest — all passing.
- Integration (manual): F-Droid APK (multi-DEX) end-to-end — success.
- Native injection test — ABI grouping and checksums verified.
- Resume test — apktool stage skipped on resume, jadx re-run, final complete.

## Remaining Limitations

- Method index depends on JavaParser; malformed JADX output may skip files with warnings.
- Full automated integration test suite not yet in repository.
- Interrupt exit code not verified in automated test.
- No native-containing real APK tested (synthetic injection used).

## Feature Expansion (current round)
- Added field_index.json generation.
- Added launch activity detection in manifest metadata.
- Added StringAnalyzer (strings.json) with URL/email/IP categorization.
- Added SecurityAnalyzer (security.json) with basic findings.
- Added `analyze` and `search` CLI commands.
- Updated output to include analysis/strings.json and analysis/security.json.

## v0.4.0 Deep Analysis
- Call graph generation (call_graph.json, unresolved_references.json).
- Network security config parsing (network_security.json).
- AI context export (ai_context.json).
- Dependency and resource relationship analyzers.
- Deep comparison with method/field-level changes.
- New analyzers integrated into pipeline.
