package unitime

import unitime.cli.DecodeCommand
import unitime.cli.InfoCommand
import unitime.cli.AnalyzeCommand
import unitime.cli.CompareCommand
import unitime.cli.SearchCommand
import unitime.cli.InspectCommand
import unitime.cli.VersionCommand

fun runClikt(cmd: Any, args: Array<String>) {
    val cls = Class.forName("com.github.ajalt.clikt.core.CoreCliktCommandKt")
    val m = cls.getMethod("main", Class.forName("com.github.ajalt.clikt.core.CoreCliktCommand"), Array<String>::class.java)
    m.invoke(null, cmd, args)
}

fun main(args: Array<String>) {
    if (args.isEmpty()) {
        println("Usage: unitime [decode|inspect|info|version|help] [options] <apk>")
        return
    }
    when (args[0]) {
        "decode" -> runClikt(DecodeCommand(), args.drop(1).toTypedArray())
        "inspect" -> runClikt(InspectCommand(), args.drop(1).toTypedArray())
        "info" -> runClikt(InfoCommand(), args.drop(1).toTypedArray())
        "analyze" -> runClikt(AnalyzeCommand(), args.drop(1).toTypedArray())
        "compare" -> runClikt(CompareCommand(), args.drop(1).toTypedArray())
        "search" -> runClikt(SearchCommand(), args.drop(1).toTypedArray())
        "version" -> {
            if (args.drop(1).contains("--json-log")) runClikt(unitime.cli.VersionCommand(), args.drop(1).toTypedArray())
            else println("UniTime ${Version.value}")
        }
        "--version" -> println("UniTime ${Version.value}")
        "help", "--help", "-h" -> println("Usage: unitime [decode|inspect|info|version|help] [options] <apk>")
        else -> runClikt(DecodeCommand(), args)
    }
}
