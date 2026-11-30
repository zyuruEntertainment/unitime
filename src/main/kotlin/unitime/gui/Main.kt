package unitime.gui

import javax.swing.*
import java.awt.*
import java.io.File

fun main() {
    SwingUtilities.invokeLater {
        val frame = JFrame("UniTime Desktop")
        frame.defaultCloseOperation = JFrame.EXIT_ON_CLOSE
        frame.setSize(800, 600)
        val panel = JPanel(BorderLayout())
        val textArea = JTextArea("Select an analysis directory to view project.json")
        textArea.isEditable = false
        val button = JButton("Open project.json")
        button.addActionListener {
            val chooser = JFileChooser()
            chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                val f = File(chooser.selectedFile, "project.json")
                textArea.text = if (f.exists()) f.readText() else "project.json not found"
            }
        }
        panel.add(button, BorderLayout.NORTH)
        panel.add(JScrollPane(textArea), BorderLayout.CENTER)
        frame.contentPane = panel
        frame.isVisible = true
    }
}
