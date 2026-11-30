package unitime.logging

import org.slf4j.LoggerFactory

object Log {
    val root = LoggerFactory.getLogger("unitime")
    fun info(msg: String) = root.info(msg)
    fun warn(msg: String) = root.warn(msg)
    fun error(msg: String, t: Throwable? = null) { if (t == null) root.error(msg) else root.error(msg, t) }
    fun debug(msg: String) = root.debug(msg)
}
