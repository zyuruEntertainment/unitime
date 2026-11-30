package unitime.pipeline

import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import unitime.Version
import unitime.analysis.ClassIndexEntry
import unitime.analysis.SecurityAnalyzer
import unitime.analysis.StringAnalyzer
import unitime.analysis.SecurityFinding
import unitime.analysis.StringFinding
import unitime.analysis.FieldIndexEntry
import unitime.analysis.DexMappingEntry
import unitime.analysis.DependencyAnalyzer
import unitime.analysis.DependencyEntry
import unitime.analysis.ResourceReferenceAnalyzer
import unitime.analysis.ResourceRelationship
import unitime.analysis.NetworkSecurityAnalyzer
import unitime.analysis.NetworkSecurityConfig
import unitime.analysis.AiContextExporter
import unitime.analysis.AiContext
import unitime.analysis.DexCrossReference
import unitime.analysis.CallGraphAnalyzer
import unitime.analysis.CallGraph
import unitime.analysis.UnresolvedReference
import unitime.analysis.ClassRelationship
import unitime.analysis.MethodReferenceEntry
import unitime.analysis.FieldReferenceEntry
import unitime.analysis.FileIndexEntry
import unitime.analysis.MethodIndexEntry
import unitime.analysis.ResourceIndexEntry
import unitime.tools.ProcessRunner
import unitime.tools.ToolInfo
import unitime.cli.DecodeOptions
import unitime.config.ConfigLoader
import unitime.errors.UnitimeError
import unitime.extraction.SafeZipExtractor
import unitime.extraction.ZipInspector
import unitime.manifest.ManifestParser
import unitime.metadata.*
import unitime.tools.ApktoolRunner
import unitime.tools.JadxRunner
import unitime.tools.ToolDetector
import unitime.util.Hash
import unitime.validation.InputValidator
import unitime.workspace.StateManager
import unitime.workspace.StageValidator
import unitime.workspace.WorkspaceManager
import java.nio.file.Path
import java.io.File
import java.nio.file.Paths
import java.time.Instant
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.writeText

object Pipeline {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun runInspect(apkRaw: String, jsonLog: Boolean = false) {
        try {
            val opts = DecodeOptions(apkPath = apkRaw)
            val apk = InputValidator.resolveAndValidate(apkRaw, opts.maxSize)
            val summary = ZipInspector.inspect(apk)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "File: ${apk.fileName}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "Size: ${java.nio.file.Files.size(apk)}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "SHA-256: ${Hash.sha256(apk)}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "Entries: ${summary.entryCount}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "DEX files: ${summary.dexFiles}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "Native ABIs: ${summary.nativeAbis}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "Has manifest: ${summary.hasManifest}", null, null, null, null)
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "inspect", "Has resources.arsc: ${summary.hasResourcesArsc}", null, null, null, null)
        } catch (e: UnitimeError) {
            unitime.logging.JsonLogger.emit(jsonLog, false, "ERROR", "inspect", e.message ?: "unknown", e::class.simpleName, e.message, null, null); kotlin.system.exitProcess(e.exitCode)
        } catch (e: Exception) {
            unitime.logging.JsonLogger.emit(jsonLog, false, "ERROR", "inspect", e.message ?: "unknown", e::class.simpleName, e.message, null, null); kotlin.system.exitProcess(1)
        }
    }

    fun runDecode(opts: DecodeOptions) {
        val warnings = mutableListOf<String>()
        val completedStages = mutableListOf<String>()
        val failedStages = mutableListOf<String>()
        val skippedStages = mutableListOf<String>()
        val intentionalSkippedStages = mutableListOf<String>()
        val skippedReasons = mutableMapOf<String, String>()
        val startedAt = Instant.now().toString()
        var exitCode = 0
        var outputRoot: Path? = null
        var status = "complete"
        var shutdownHook: Thread? = null
        val emit: (String, String, String, String?, String?, String?, String?) -> Unit = { level, event, msg, exType, exMsg, tool, stream ->
            unitime.logging.JsonLogger.emit(
                jsonLog = opts.jsonLog,
                quiet = opts.quiet,
                level = level,
                event = event,
                message = msg,
                exceptionType = exType,
                exceptionMessage = exMsg,
                tool = tool,
                stream = stream,
            )
        }
        val log: (String) -> Unit = { msg -> emit("INFO", "stage", msg, null, null, null, null) }

        try {
            val config = ConfigLoader.load(opts.config)
            val apk = InputValidator.resolveAndValidate(opts.apkPath, opts.maxSize)

            // dependency preflight
            val (apktool, jadx) = ToolDetector.detect(config)
            if (apktool == null) {
                // apktool mandatory
                throw UnitimeError.MissingDependency("apktool not found on PATH or config. Install Apktool and ensure it is executable.")
            }

            // output name derivation requires manifest package/label; but manifest not decoded yet.
            // We'll derive using ZIP inspection + apktool later. For now derive from filename; update after manifest decode? 
            // Spec: derive intelligently from metadata. We'll do a quick apktool decode first into temp? Instead: derive name after manifest decode impossible before workspace.
            // Approach: create workspace with filename-based name first, but if manifest gives label, rename? Complex. 
            // Simpler: run apktool decode into a temp staging to read manifest label? Overkill.
            // Decision: derive name from filename initially; after manifest decode, if --name not provided and label differs, we do NOT rename (avoid complexity). 
            // But spec wants intelligent. We can read binary manifest? Not without tool. 
            // Compromise: use apk filename stem as default; if apktool available, we could decode manifest only? Apktool always decodes all.
            // We'll keep filename-based default; document limitation. Actually we can improve: after Apktool decodes into output, parse manifest and if output name was derived from filename and label present, it's too late.
            // Better: decode into a temp workspace first, then determine name, then move. Too much.
            // Final decision: derive from filename stem by default; allow --name. Acceptable for v1? Spec says intelligently from metadata. 
            // We'll attempt to get package name via aapt2 if available (optional) before workspace; else filename.
            var derivedLabel: String? = opts.name
            var derivedPackage: String? = null
            // Try aapt2 for label/package (optional)
            val aapt2 = ToolDetector.find("aapt2", null)
            if (aapt2 != null && opts.name == null) {
                try {
                    val r = ProcessRunner.run(listOf(aapt2, "dump", "badging", apk.toString()), timeoutSeconds = 120)
                    val mLabel = Regex("application-label:'([^']*)'").find(r.stdout)?.groupValues?.get(1)
                    val mPkg = Regex("package: name='([^']*)'").find(r.stdout)?.groupValues?.get(1)
                    derivedLabel = mLabel
                    derivedPackage = mPkg
                } catch (_: Exception) {}
            }

            val outputBase = opts.outputRoot.toAbsolutePath().normalize()
            outputBase.createDirectories()
            val apkStem = apk.fileName.toString().removeSuffix(".apk").removeSuffix(".APK")
            val name = WorkspaceManager.resolveOutputName(opts.name ?: derivedLabel, derivedLabel, derivedPackage, apkStem)
            val target = if (opts.resume) {
                outputBase.resolve(name)
            } else {
                WorkspaceManager.ensureNoCollision(outputBase, name, opts.force, opts.yes)
            }
            outputRoot = target
            WorkspaceManager.createSkeleton(target)

            val stateFile = target.resolve(".unitime/state.json")
            val state = StateManager(stateFile)
            state.load()
            val hook = Thread {
                try { state.markFailed("interrupted") } catch (_: Exception) {}
                Runtime.getRuntime().halt(7)
            }
            shutdownHook = hook
            Runtime.getRuntime().addShutdownHook(hook)

            val tempDir = WorkspaceManager.tempDir(opts.tempDir)


            // copy original apk
            val originalApk = target.resolve("original").resolve(apk.fileName.toString())
            java.nio.file.Files.copy(apk, originalApk, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            val apkSha = Hash.sha256(apk)
            state.inputApkSha256 = apkSha
            if (opts.resume) {
                // APK identity validation
                val storedSha = state.inputApkSha256
                if (storedSha != null && storedSha != apkSha) {
                    emit("WARN", "resume", "APK checksum mismatch; resetting all stages", null, null, null, null)
                    for (st in state.completedStages()) state.resetStage(st)
                }
                // Artifact validation + dependency invalidation
                val dependents = mapOf(
                    "extraction" to listOf("manifest","resources","assets","native","dex","smali","jadx","metadata","analysis","report"),
                    "apktool" to listOf("manifest","resources","assets","native","smali"),
                    "manifest" to listOf("metadata","analysis","report"),
                    "dex" to listOf("smali","jadx","analysis"),
                    "jadx" to listOf("analysis"),
                    "metadata" to listOf("report","analysis"),
                    "analysis" to listOf("report"),
                )
                val invalid = mutableSetOf<String>()
                for (st in state.completedStages()) {
                    val skipped = state.skippedStages().contains(st)
                    if (!StageValidator.validate(st, target, skipped)) {
                        invalid.add(st)
                    }
                }
                // propagate downstream
                val toReset = mutableSetOf<String>()
                fun collect(s: String) {
                    if (toReset.contains(s)) return
                    toReset.add(s)
                    dependents[s]?.forEach { collect(it) }
                }
                for (s in invalid) collect(s)
                for (s in toReset) {
                    if (state.completedStages().contains(s)) state.resetStage(s)
                }
            }



            // ZIP inspect
            val zipSummary = ZipInspector.inspect(apk)

            // Safe extraction
            state.markStageStarted("extraction")
            if (opts.keepRaw) {
                try {
                    SafeZipExtractor.extractAll(apk, target.resolve("original/extracted"), true)
                } catch (e: Exception) {
                    warnings.add("Extraction warning: ${e.message}")
                }
            }

            state.markStageCompleted("extraction")

            state.markStageStarted("dex")
            // DEX list
            val dexFiles = zipSummary.dexFiles

            // copy dex to dex/
            for (d in dexFiles) {
                val src = target.resolve("original/extracted").resolve(d)
                val dst = target.resolve("dex").resolve(d)
                if (src.exists()) java.nio.file.Files.copy(src, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }

            // Stage: Apktool decode (manifest + resources + smali)
            val apktoolOut = tempDir.resolve("apktool-out")
            if (!state.isCompleted("apktool")) state.markStageStarted("apktool")
            val apktoolResult = if (state.isCompleted("apktool")) {
                // trust if exists
                null
            } else {
                ApktoolRunner.decode(apktool!!.path, apk.toFile(), apktoolOut.toFile(), log, onStdoutLine = { line -> emit("INFO","apktool_stdout",line,null,null,"apktool","stdout") }, onStderrLine = { line -> emit("WARN","apktool_stderr",line,null,null,"apktool","stderr") })
            }
            // Move apktool outputs into canonical locations
            // Apktool output contains AndroidManifest.xml, res/, assets/, lib/, smali/, smali_classes2/...
            val decodedRoot = if (apktoolResult == null) apktoolOut else apktoolOut
            // If apktool failed
            var apktoolOk = true
            if (apktoolResult != null && apktoolResult.exitCode != 0) {
                apktoolOk = false
                warnings.add("Apktool failed: ${apktoolResult.stderr.take(500)}")
                failedStages.add("apktool")
                state.markStageFailed("apktool", apktoolResult.stderr.take(200))
            } else if (apktoolResult != null) {
                completedStages.add("apktool")
                state.markStageCompleted("apktool")
            }

            // Copy manifest
            val decodedManifest = decodedRoot.resolve("AndroidManifest.xml")
            if (decodedManifest.exists()) {
                target.resolve("manifest/AndroidManifest.xml").toFile().parentFile.mkdirs()
                java.nio.file.Files.copy(decodedManifest, target.resolve("manifest/AndroidManifest.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } else if (target.resolve("original/extracted/AndroidManifest.xml").exists()) {
                // fallback: leave binary
            }

            state.markStageStarted("resources")
            // Copy resources
            val decodedRes = decodedRoot.resolve("res")
            if (decodedRes.exists()) {
                copyDir(decodedRes.toFile(), target.resolve("resources/res").toFile())
            }

            state.markStageStarted("assets")
            // Copy assets
            val decodedAssets = decodedRoot.resolve("assets")
            if (decodedAssets.exists()) {
                copyDir(decodedAssets.toFile(), target.resolve("assets").toFile())
            } else if (target.resolve("original/extracted/assets").exists()) {
                copyDir(target.resolve("original/extracted/assets").toFile(), target.resolve("assets").toFile())
            }

            state.markStageCompleted("resources")
            state.markStageCompleted("assets")
            state.markStageStarted("native")
            // Copy native libs
            if (!opts.noNative) {
                val decodedLib = decodedRoot.resolve("lib")
                if (decodedLib.exists()) {
                    copyDir(decodedLib.toFile(), target.resolve("native/lib").toFile())
                } else if (target.resolve("original/extracted/lib").exists()) {
                    copyDir(target.resolve("original/extracted/lib").toFile(), target.resolve("native/lib").toFile())
                }
            } else {
                skippedStages.add("native")
                intentionalSkippedStages.add("native")
                state.markStageSkipped("native", "--no-native flag (intentional)", true)
                skippedReasons["native"] = "--no-native flag (intentional)"
            }
            state.markStageCompleted("native")

            state.markStageCompleted("dex")
            state.markStageStarted("smali")
            // Smali: apktool outputs smali, smali_classes2, ...
            if (!opts.noSmali) {
                val smaliDirs = decodedRoot.toFile().listFiles()?.filter { it.isDirectory && it.name.startsWith("smali") } ?: emptyList()
                for (sd in smaliDirs) {
                    // map to dex name: smali -> classes.dex, smali_classes2 -> classes2.dex
                    val dexName = if (sd.name == "smali") "classes.dex" else {
                        val n = sd.name.removePrefix("smali_classes")
                        if (n.isEmpty()) "classes.dex" else "classes$n.dex"
                    }
                    val dest = target.resolve("smali").resolve(dexName)
                    dest.toFile().mkdirs()
                    copyDir(sd, dest.toFile())
                }
            } else {
                skippedStages.add("smali")
                intentionalSkippedStages.add("smali")
                state.markStageSkipped("smali", "--no-smali flag (intentional)", true)
                skippedReasons["smali"] = "--no-smali flag (intentional)"
            }
            if (opts.noSmali) { /* skipped */ } else { state.markStageCompleted("smali") }

            // Parse manifest
            state.markStageStarted("manifest")
            val manifestMeta0 = ManifestParser.parse(target.resolve("manifest/AndroidManifest.xml").toFile())
            state.markStageCompleted("manifest")
            // Augment from apktool.yml (versionCode, versionName, sdk info)
            val apktoolYml = decodedRoot.resolve("apktool.yml").toFile()
            var manifestMeta = manifestMeta0
            if (apktoolYml.exists()) {
                val txt = apktoolYml.readText()
                val vc = unitime.util.YamlScalars.normalize(Regex("versionCode:\\s*(.+)").find(txt)?.groupValues?.get(1)?.trim())
                val vn = unitime.util.YamlScalars.normalize(Regex("versionName:\\s*(.+)").find(txt)?.groupValues?.get(1)?.trim())
                val minSdk = unitime.util.YamlScalars.normalize(Regex("minSdkVersion:\\s*(.+)").find(txt)?.groupValues?.get(1)?.trim())
                val targetSdk = unitime.util.YamlScalars.normalize(Regex("targetSdkVersion:\\s*(.+)").find(txt)?.groupValues?.get(1)?.trim())
                manifestMeta = manifestMeta0.copy(
                    versionCode = manifestMeta0.versionCode ?: vc,
                    versionName = manifestMeta0.versionName ?: vn,
                    minSdk = manifestMeta0.minSdk ?: minSdk,
                    targetSdk = manifestMeta0.targetSdk ?: targetSdk,
                )
            }
            // write manifest.json
            target.resolve("metadata").createDirectories()
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/manifest.json"), json.encodeToString(ManifestMetadata.serializer(), manifestMeta))

            // Native libraries metadata
            val nativeLibs = mutableListOf<NativeLibInfo>()
            val nativeRoot = target.resolve("native/lib").toFile()
            if (nativeRoot.exists()) {
                nativeRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".so") }.forEach { f ->
                    val abi = f.parentFile.name
                    nativeLibs.add(NativeLibInfo(abi, f.name, f.length(), Hash.sha256(f)))
                }
            }
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/native_libraries.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(NativeLibInfo.serializer()), nativeLibs))

            // Java decompilation
            if (!opts.noSource && jadx != null) {
                if (!state.isCompleted("jadx")) {
                    state.markStageStarted("jadx")
                    val jadxOut = tempDir.resolve("jadx-out")
                    val inputForJadx = apk.toFile() // jadx can take apk
                    val jr = JadxRunner.decompile(jadx.path, inputForJadx, jadxOut.toFile(), log, onStdoutLine = { line -> emit("INFO","jadx_stdout",line,null,null,"jadx","stdout") }, onStderrLine = { line -> emit("WARN","jadx_stderr",line,null,null,"jadx","stderr") })
                    if (jr.exitCode != 0) {
                        warnings.add("JADX failed or partial: ${jr.stderr.take(300)}")
                        failedStages.add("jadx")
                        state.markStageFailed("jadx", jr.stderr.take(200))
                    } else {
                        completedStages.add("jadx")
                        state.markStageCompleted("jadx")
                    }
                    // copy output
                    if (jadxOut.exists()) copyDir(jadxOut.toFile(), target.resolve("source/java").toFile())
                }
            } else if (!opts.noSource && jadx == null) {
                warnings.add("jadx not found; skipping Java decompilation")
                skippedStages.add("jadx")
                skippedReasons["jadx"] = "jadx not found"
                state.markStageSkipped("jadx", "jadx not found", false)
            } else if (opts.noSource) {
                skippedStages.add("jadx")
                intentionalSkippedStages.add("jadx")
                state.markStageSkipped("jadx", "--no-source flag (intentional)", true)
                skippedReasons["jadx"] = "--no-source flag (intentional)"
            }

            state.markStageStarted("metadata")
            // Metadata files
            val apkMeta = ApkMetadata(
                originalFilename = apk.fileName.toString(),
                inputPath = apk.toString(),
                size = java.nio.file.Files.size(apk),
                sha256 = apkSha,
                entryCount = zipSummary.entryCount,
                dexFiles = dexFiles,
                nativeAbis = zipSummary.nativeAbis,
                hasManifest = zipSummary.hasManifest,
                hasResourcesArsc = zipSummary.hasResourcesArsc,
                createdAt = Instant.now().toString(),
                unitimeVersion = Version.value,
            )
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/apk.json"), json.encodeToString(ApkMetadata.serializer(), apkMeta))

            val checksums = Checksums(apkSha256 = apkSha)
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/checksums.json"), json.encodeToString(Checksums.serializer(), checksums))

            val toolVersions = ToolVersions(apktool = apktool.version, jadx = jadx?.version, unitime = Version.value)
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/tool_versions.json"), json.encodeToString(ToolVersions.serializer(), toolVersions))

            state.markStageStarted("analysis")
            // File index
            val fileIndex = buildFileIndex(target)
            target.resolve("analysis").createDirectories()
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/file_index.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(FileIndexEntry.serializer()), fileIndex))

            // Class index (from source/java file paths)
            val classIndex = buildClassIndex(target, dexFiles)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/class_index.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ClassIndexEntry.serializer()), classIndex))

            val methodIndex = buildMethodIndex(target, warnings)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/method_index.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(MethodIndexEntry.serializer()), methodIndex))

            val fieldIndex = buildFieldIndex(target, warnings)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/field_index.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(FieldIndexEntry.serializer()), fieldIndex))

            // Dependency analysis
            val deps = DependencyAnalyzer.analyze(classIndex.map { it.fqn })
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/dependency.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(DependencyEntry.serializer()), deps))

            // Resource relationships
            val resRels = ResourceReferenceAnalyzer.analyze(target)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/resource_relationships.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ResourceRelationship.serializer()), resRels))

            // Network security analysis
            val netSec = NetworkSecurityAnalyzer.analyze(target)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/network_security.json"), json.encodeToString(NetworkSecurityConfig.serializer(), netSec))

            // Package hierarchy
            val pkgHierarchy = buildPackageHierarchy(classIndex)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/package_hierarchy.json"), json.encodeToString(pkgHierarchy))

            // Resource index
            val resIndex = buildResourceIndex(target)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/resource_index.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ResourceIndexEntry.serializer()), resIndex))

            // DEX mapping
            val dexMapping = dexFiles.map { d -> DexMappingEntry(d, smaliDir = "smali/$d", sourceCount = countFiles(target.resolve("source/java"))) }
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/dex_mapping.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(DexMappingEntry.serializer()), dexMapping))

            // DEX cross-reference
            val (classRels, methodRefs, fieldRefs) = DexCrossReference.analyze(target.resolve("dex").toFile())
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/class_relationships.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ClassRelationship.serializer()), classRels))
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/method_references.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(MethodReferenceEntry.serializer()), methodRefs))
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/field_references.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(FieldReferenceEntry.serializer()), fieldRefs))

            val (callGraph, unresolved) = CallGraphAnalyzer.build(methodRefs, classRels.map { it.className }.toSet())
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/call_graph.json"), json.encodeToString(CallGraph.serializer(), callGraph))
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/unresolved_references.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(UnresolvedReference.serializer()), unresolved))

            // Strings analysis
            val strings = StringAnalyzer.analyze(target)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/strings.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(StringFinding.serializer()), strings))

            // Security analysis
            val rawManifest = target.resolve("manifest/AndroidManifest.xml").toFile().let { if (it.exists()) it.readText() else null }
            val security = SecurityAnalyzer.analyze(manifestMeta, rawManifest)
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/security.json"), json.encodeToString(kotlinx.serialization.builtins.ListSerializer(SecurityFinding.serializer()), security))

            // AI context export
            val aiCtx = AiContextExporter.build(
                projectName = name,
                packageName = manifestMeta.packageName,
                versionName = manifestMeta.versionName,
                versionCode = manifestMeta.versionCode,
                classes = classIndex.map { it.fqn },
                dependencies = deps.map { it.namespace },
                security = security.map { it.title },
            )
            unitime.util.AtomicFiles.writeText(target.resolve("analysis/ai_context.json"), json.encodeToString(AiContext.serializer(), aiCtx))

            // project.json
            val manifestExists = target.resolve("manifest/AndroidManifest.xml").toFile().exists()
            val degradedSkipped = skippedStages.filter { it !in intentionalSkippedStages }
            status = if (!manifestExists) "failed" else if (failedStages.isNotEmpty() || degradedSkipped.isNotEmpty() || warnings.isNotEmpty()) "partial" else "complete"

            val projectDescriptor = ProjectDescriptor(
                unitimeVersion = Version.value,
                projectName = name,
                sourceApk = mapOf("filename" to apk.fileName.toString(), "size" to java.nio.file.Files.size(apk).toString(), "sha256" to apkSha),
                packageName = manifestMeta.packageName,
                versionCode = manifestMeta.versionCode,
                versionName = manifestMeta.versionName,
                minSdk = manifestMeta.minSdk,
                targetSdk = manifestMeta.targetSdk,
                createdAt = Instant.now().toString(),
                tools = mapOf("apktool" to apktool.version, "jadx" to jadx?.version),
                status = status,
                directories = mapOf(
                    "source" to "source/java",
                    "smali" to "smali",
                    "resources" to "resources/res",
                    "assets" to "assets",
                    "native" to "native/lib",
                ),
                counts = mapOf(
                    "dexFiles" to dexFiles.size,
                    "classes" to classIndex.size,
                    "resources" to resIndex.size,
                    "nativeLibraries" to nativeLibs.size,
                    "extractedFiles" to fileIndex.size,
                ),
            )
            // ProjectDescriptor.sourceApk is Map<String,Any?> not serializable by default; need custom. 
            // We'll instead write a manual JSON string.
            unitime.util.AtomicFiles.writeText(target.resolve("project.json"), json.encodeToString(ProjectDescriptor.serializer(), projectDescriptor))

            // Analysis availability metadata
            val avail = mutableMapOf<String, String>()
            avail["sourceJava"] = if (target.resolve("source/java").toFile().walkTopDown().any { it.isFile }) "available" else "unavailable"
            avail["classIndex"] = if (classIndex.isNotEmpty()) "available" else "empty"
            avail["methodIndex"] = if (methodIndex.isNotEmpty()) "available" else "empty"
            avail["fieldIndex"] = if (fieldIndex.isNotEmpty()) "available" else "empty"
            avail["dependency"] = if (classIndex.isNotEmpty()) "available" else "skipped_no_classes"
            avail["jadx"] = if (jadx != null) "available" else "unavailable"
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/analysis_availability.json"), json.encodeToString(avail))
            state.markStageCompleted("metadata")

            state.markStageCompleted("analysis")

            // reconstruction status
            status = unitime.util.ReconstructionStatusClassifier.classify(
                target.resolve("manifest/AndroidManifest.xml").toFile().exists(),
                failedStages, skippedStages, intentionalSkippedStages, warnings)
            val recon = ReconstructionStatus(
                status = status,
                startedAt = startedAt,
                completedAt = Instant.now().toString(),
                completedStages = completedStages,
                failedStages = failedStages,
                skippedStages = skippedStages,
                warnings = warnings,
            )
            unitime.util.AtomicFiles.writeText(target.resolve("metadata/reconstruction.json"), json.encodeToString(ReconstructionStatus.serializer(), recon))

            // report
            state.markStageStarted("report")
            generateReport(target, apkMeta, manifestMeta, dexFiles, nativeLibs, fileIndex, warnings, failedStages, status, apktool, jadx)
            state.markStageCompleted("report")

            // warnings.log
            unitime.util.AtomicFiles.writeText(target.resolve("reports/warnings.log"), warnings.joinToString("\n"))

            // state update
            for (s in completedStages) state.markCompleted(s)
            for (s in failedStages) state.markFailed(s)
            for (s in skippedStages) state.markSkipped(s, skippedReasons[s] ?: "unknown", s in intentionalSkippedStages)

            state.markStageStarted("cleanup")
            // cleanup temp
            tempDir.toFile().deleteRecursively()
            state.markStageCompleted("cleanup")

            // final summary
            emit("INFO", "summary", "UniTime reconstruction complete.", null, null, null, null)
            emit("INFO", "summary", "Output: $target", null, null, null, null)
            emit("INFO", "summary", "Status: $status", null, null, null, null)
            emit("INFO", "summary", "DEX files: ${dexFiles.size}", null, null, null, null)
            emit("INFO", "summary", "Classes (approx): ${classIndex.size}", null, null, null, null)
            emit("INFO", "summary", "Resources: ${resIndex.size}", null, null, null, null)
            emit("INFO", "summary", "Native libs: ${nativeLibs.size}", null, null, null, null)
            if (warnings.isNotEmpty()) emit("WARN", "summary", "Warnings: ${warnings.size}", null, null, null, null)

            if (failedStages.isNotEmpty()) exitCode = 6
        } catch (e: UnitimeError) {
            emit("ERROR", "error", e.message ?: "unknown", e::class.simpleName, e.message, null, null)
            exitCode = e.exitCode
            status = "failed"
        } catch (e: Exception) {
            emit("ERROR", "error", e.message ?: "unknown", e::class.simpleName, e.message, null, null)
            emit("ERROR", "exception", e.message ?: "unknown", e::class.simpleName, e.stackTraceToString(), null, null)
            exitCode = 1
            status = "failed"
        } finally {
            shutdownHook?.let { try { Runtime.getRuntime().removeShutdownHook(it) } catch (_: Exception) {} }
        }

        if (exitCode != 0 && exitCode != 6) {
            // keep partial output
        }
        if (exitCode != 0) kotlin.system.exitProcess(exitCode)
    }

    // ---------- helpers ----------

    private fun copyDir(src: java.io.File, dst: java.io.File) {
        if (!src.exists()) return
        dst.mkdirs()
        src.walkTopDown().forEach { f ->
            val rel = f.relativeTo(src)
            val target = File(dst, rel.path)
            if (f.isDirectory) target.mkdirs() else {
                target.parentFile?.mkdirs()
                f.copyTo(target, overwrite = true)
            }
        }
    }

    private fun buildFileIndex(root: Path): List<FileIndexEntry> {
        val list = mutableListOf<FileIndexEntry>()
        root.toFile().walkTopDown().forEach { f ->
            if (f.isFile) {
                val rel = f.relativeTo(root.toFile()).path.replace('\\', '/')
                if (rel.startsWith(".unitime")) return@forEach
                val type = when {
                    rel.endsWith(".java") -> "java"
                    rel.endsWith(".smali") -> "smali"
                    rel.endsWith(".xml") -> "xml"
                    rel.endsWith(".dex") -> "dex"
                    rel.endsWith(".so") -> "native"
                    rel.endsWith(".json") -> "json"
                    rel.endsWith(".apk") -> "apk"
                    else -> "file"
                }
                list.add(FileIndexEntry(rel, f.length(), Hash.sha256(f), type, null))
            }
        }
        return list
    }

    private fun buildClassIndex(root: Path, dexFiles: List<String>): List<ClassIndexEntry> {
        val list = mutableListOf<ClassIndexEntry>()
        val srcRoot = root.resolve("source/java").toFile()
        if (srcRoot.exists()) {
            srcRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".java") }.forEach { f ->
                val rel = f.relativeTo(srcRoot).path.replace('\\', '/')
                val fqn = rel.removeSuffix(".java").replace('/', '.')
                val pkg = fqn.substringBeforeLast('.', "")
                list.add(ClassIndexEntry(
                    fqn = fqn,
                    packageName = pkg,
                    sourcePath = "source/java/$rel",
                    smaliPath = null,
                    dex = null,
                    modifiers = null,
                    methodCount = null,
                    fieldCount = null,
                    innerClasses = emptyList(),
                ))
            }
        }
        return list
    }

    private fun buildPackageHierarchy(classes: List<ClassIndexEntry>): Map<String, List<String>> {
        // nested map: package -> list of class simple names
        val map = mutableMapOf<String, MutableList<String>>()
        for (c in classes) {
            val pkg = c.packageName ?: ""
            map.getOrPut(pkg) { mutableListOf() }.add(c.fqn.substringAfterLast('.'))
        }
        return map.mapValues { it.value }
    }

    private fun buildResourceIndex(root: Path): List<ResourceIndexEntry> {
        val list = mutableListOf<ResourceIndexEntry>()
        val resRoot = root.resolve("resources/res").toFile()
        if (resRoot.exists()) {
            resRoot.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(resRoot).path.replace('\\', '/')
                // type from parent dir name (e.g., layout, drawable-hdpi)
                val parts = rel.split("/")
                val dir = if (parts.size > 1) parts[0] else ""
                val type = dir.substringBefore('-')
                val name = f.nameWithoutExtension
                val qualifiers = if (dir.contains('-')) dir.substringAfter('-') else null
                list.add(ResourceIndexEntry(type = type, name = name, qualifiers = qualifiers, path = "resources/res/$rel", id = null))
            }
        }
        return list
    }

    private fun buildMethodIndex(root: Path, warnings: MutableList<String>): List<MethodIndexEntry> {
        val list = mutableListOf<MethodIndexEntry>()
        val srcRoot = root.resolve("source/java").toFile()
        if (!srcRoot.exists()) return list
        val jp = com.github.javaparser.JavaParser()
        srcRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".java") }.forEach { f ->
            val rel = f.relativeTo(srcRoot).path.replace('\\', '/')
            val className = rel.removeSuffix(".java").replace('/', '.')
            try {
                val cu = jp.parse(f).result.orElse(null) ?: return@forEach
                cu.findAll(com.github.javaparser.ast.body.MethodDeclaration::class.java).forEach { m ->
                    val params = m.parameters.map { it.type.asString() }
                    list.add(MethodIndexEntry(
                        className = className,
                        name = m.nameAsString,
                        signature = "${m.nameAsString}(${params.joinToString(",")})",
                        returnType = m.type.asString(),
                        parameters = params,
                        access = m.accessSpecifier.name.lowercase(),
                    ))
                }
                cu.findAll(com.github.javaparser.ast.body.ConstructorDeclaration::class.java).forEach { c ->
                    val params = c.parameters.map { it.type.asString() }
                    list.add(MethodIndexEntry(
                        className = className,
                        name = c.nameAsString,
                        signature = "${c.nameAsString}(${params.joinToString(",")})",
                        returnType = "void",
                        parameters = params,
                        access = c.accessSpecifier.name.lowercase(),
                    ))
                }
            } catch (e: Exception) {
                warnings.add("Method index parse failed for $rel: ${e.message?.take(120)}")
            }
        }
        return list
    }

    private fun buildFieldIndex(root: Path, warnings: MutableList<String>): List<FieldIndexEntry> {
        val list = mutableListOf<FieldIndexEntry>()
        val srcRoot = root.resolve("source/java").toFile()
        if (!srcRoot.exists()) return list
        val jp = com.github.javaparser.JavaParser()
        srcRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".java") }.forEach { f ->
            val rel = f.relativeTo(srcRoot).path.replace('\\', '/')
            val className = rel.removeSuffix(".java").replace('/', '.')
            try {
                val cu = jp.parse(f).result.orElse(null) ?: return@forEach
                cu.findAll(com.github.javaparser.ast.body.FieldDeclaration::class.java).forEach { fld ->
                    for (v in fld.variables) {
                        list.add(FieldIndexEntry(
                            className = className,
                            name = v.nameAsString,
                            type = v.type.asString(),
                            access = fld.accessSpecifier.name.lowercase(),
                        ))
                    }
                }
            } catch (e: Exception) {
                warnings.add("Field index parse failed for $rel: ${e.message?.take(120)}")
            }
        }
        return list
    }

    private fun countFiles(p: Path): Int = p.toFile().walkTopDown().count { it.isFile }


    private fun generateReport(root: Path, apkMeta: ApkMetadata, manifestMeta: ManifestMetadata, dexFiles: List<String>, nativeLibs: List<NativeLibInfo>, fileIndex: List<FileIndexEntry>, warnings: List<String>, failed: List<String>, status: String, apktool: unitime.tools.ToolInfo?, jadx: unitime.tools.ToolInfo?) {
        val sb = StringBuilder()
        sb.appendLine("# UniTime Reconstruction Report")
        sb.appendLine()
        sb.appendLine("- Status: $status")
        sb.appendLine("- APK: ${apkMeta.originalFilename}")
        sb.appendLine("- Size: ${apkMeta.size}")
        sb.appendLine("- SHA-256: ${apkMeta.sha256}")
        sb.appendLine("- Package: ${manifestMeta.packageName}")
        sb.appendLine("- Version: ${manifestMeta.versionName} (${manifestMeta.versionCode})")
        sb.appendLine("- minSdk: ${manifestMeta.minSdk}, targetSdk: ${manifestMeta.targetSdk}")
        sb.appendLine("- DEX files: ${dexFiles.size}")
        sb.appendLine("- Resources: ${fileIndex.count { it.type in listOf("xml") }}")
        sb.appendLine("- Native libs: ${nativeLibs.size}")
        sb.appendLine("- Extracted files: ${fileIndex.size}")
        sb.appendLine("- Apktool: ${apktool?.version}")
        sb.appendLine("- JADX: ${jadx?.version}")
        sb.appendLine()
        sb.appendLine("## Warnings")
        if (warnings.isEmpty()) sb.appendLine("None") else warnings.forEach { sb.appendLine("- $it") }
        sb.appendLine()
        sb.appendLine("## Failed stages")
        if (failed.isEmpty()) sb.appendLine("None") else failed.forEach { sb.appendLine("- $it") }
        root.resolve("reports").createDirectories()
        unitime.util.AtomicFiles.writeText(root.resolve("reports/reconstruction_report.md"), sb.toString())
    }
}
