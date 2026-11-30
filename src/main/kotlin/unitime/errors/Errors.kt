package unitime.errors

sealed class UnitimeError(val exitCode: Int, message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Usage(msg: String) : UnitimeError(2, msg)
    class InvalidApk(msg: String, cause: Throwable? = null) : UnitimeError(3, msg, cause)
    class MissingDependency(msg: String) : UnitimeError(4, msg)
    class Io(msg: String, cause: Throwable? = null) : UnitimeError(5, msg, cause)
    class Partial(msg: String) : UnitimeError(6, msg)
    class Interrupted(msg: String) : UnitimeError(7, msg)
    class General(msg: String, cause: Throwable? = null) : UnitimeError(1, msg, cause)
}
