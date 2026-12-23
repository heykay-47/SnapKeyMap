package com.heykay.snapkeymap

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** The text users see, read from strings.xml. Gradle runs unit tests in the app directory. */
object EnglishTexts : Texts {
    private val byName: Map<String, String> = run {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml"))
            .getElementsByTagName("string")
        (0 until nodes.length).map { nodes.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent.replace(Regex("""\\(['"])"""), "$1") }
    }
    private val nameById: Map<Int, String> = R.string::class.java.fields.associate { it.getInt(null) to it.name }

    override fun get(id: Int, vararg args: Any): String {
        val text = byName.getValue(nameById.getValue(id))
        return if (args.isEmpty()) text else text.format(*args)
    }
}
