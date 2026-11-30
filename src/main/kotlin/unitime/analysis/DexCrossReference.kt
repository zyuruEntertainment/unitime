package unitime.analysis

import kotlinx.serialization.Serializable
import org.jf.dexlib2.Opcode
import org.jf.dexlib2.dexbacked.DexBackedClassDef
import org.jf.dexlib2.dexbacked.DexBackedDexFile
import org.jf.dexlib2.iface.instruction.Instruction
import org.jf.dexlib2.iface.instruction.formats.Instruction22c
import org.jf.dexlib2.iface.instruction.formats.Instruction35c
import org.jf.dexlib2.iface.reference.FieldReference
import org.jf.dexlib2.iface.reference.MethodReference
import java.io.File

@Serializable
data class ClassRelationship(
    val className: String,
    val superclass: String?,
    val interfaces: List<String> = emptyList(),
)

@Serializable
data class MethodReferenceEntry(
    val callerClass: String,
    val callerMethod: String,
    val callees: List<String>,
)

@Serializable
data class FieldReferenceEntry(
    val accessorClass: String,
    val accessorMethod: String,
    val fields: List<String>,
)

object DexCrossReference {
    fun analyze(dexDir: File): Triple<List<ClassRelationship>, List<MethodReferenceEntry>, List<FieldReferenceEntry>> {
        val classes = mutableListOf<ClassRelationship>()
        val methodRefs = mutableListOf<MethodReferenceEntry>()
        val fieldRefs = mutableListOf<FieldReferenceEntry>()
        val dexFiles = dexDir.listFiles()?.filter { it.isFile && it.name.endsWith(".dex") } ?: emptyList()
        for (dex in dexFiles) {
            try {
                val df = org.jf.dexlib2.DexFileFactory.loadDexFile(dex, org.jf.dexlib2.Opcodes.getDefault())
                for (cls in df.classes) {
                    classes.add(ClassRelationship(cls.type, cls.superclass, cls.interfaces.toList()))
                    for (m in cls.methods) {
                        val callees = linkedSetOf<String>()
                        val fields = linkedSetOf<String>()
                        val code = m.implementation
                        if (code != null) {
                            for (inst in code.instructions) {
                                when (inst.opcode) {
                                    Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_STATIC, Opcode.INVOKE_DIRECT,
                                    Opcode.INVOKE_SUPER, Opcode.INVOKE_INTERFACE -> {
                                        if (inst is Instruction35c) {
                                            val ref = inst.reference
                                            if (ref is MethodReference) {
                                                callees.add("${ref.definingClass}->${ref.name}${ref.parameterTypes}${ref.returnType}")
                                            }
                                        }
                                    }
                                    else -> {}
                                }
                                // field access
                                if (inst.opcode == Opcode.IGET || inst.opcode == Opcode.IPUT ||
                                    inst.opcode == Opcode.SGET || inst.opcode == Opcode.SPUT ||
                                    inst.opcode == Opcode.IGET_BOOLEAN || inst.opcode == Opcode.IGET_BYTE ||
                                    inst.opcode == Opcode.IGET_CHAR || inst.opcode == Opcode.IGET_SHORT ||
                                    inst.opcode == Opcode.IGET_WIDE || inst.opcode == Opcode.IPUT_BOOLEAN ||
                                    inst.opcode == Opcode.IPUT_BYTE || inst.opcode == Opcode.IPUT_CHAR ||
                                    inst.opcode == Opcode.IPUT_SHORT || inst.opcode == Opcode.IPUT_WIDE ||
                                    inst.opcode == Opcode.SGET_BOOLEAN || inst.opcode == Opcode.SGET_BYTE ||
                                    inst.opcode == Opcode.SGET_CHAR || inst.opcode == Opcode.SGET_SHORT ||
                                    inst.opcode == Opcode.SGET_WIDE || inst.opcode == Opcode.SPUT_BOOLEAN ||
                                    inst.opcode == Opcode.SPUT_BYTE || inst.opcode == Opcode.SPUT_CHAR ||
                                    inst.opcode == Opcode.SPUT_SHORT || inst.opcode == Opcode.SPUT_WIDE) {
                                    if (inst is Instruction22c) {
                                        val ref = inst.reference
                                        if (ref is FieldReference) {
                                            fields.add("${ref.definingClass}->${ref.name}:${ref.type}")
                                        }
                                    }
                                }
                            }
                        }
                        if (callees.isNotEmpty()) {
                            methodRefs.add(MethodReferenceEntry(cls.type, "${m.name}${m.parameterTypes}", callees.toList()))
                        }
                        if (fields.isNotEmpty()) {
                            fieldRefs.add(FieldReferenceEntry(cls.type, "${m.name}${m.parameterTypes}", fields.toList()))
                        }
                    }
                }
            } catch (e: Exception) {
                // skip
            }
        }
        return Triple(classes, methodRefs, fieldRefs)
    }
}
