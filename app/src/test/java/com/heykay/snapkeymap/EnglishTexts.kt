package com.heykay.snapkeymap

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** The text users see, read from strings.xml. Gradle runs unit tests in the app directory. */
object EnglishTexts : Texts {
    private val byName: Map<String, String> = run {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml"))
        fun elements(tag: String) = document.getElementsByTagName(tag).let { nodes ->
            (0 until nodes.length).map { nodes.item(it) as Element }
        }
        val plurals = elements("item").associateBy {
            "${(it.parentNode as Element).getAttribute("name")}/${it.getAttribute("quantity")}"
        }
        (elements("string").associateBy { it.getAttribute("name") } + plurals)
            .mapValues { (_, element) -> element.textContent.replace(Regex("""\\(['"])"""), "$1") }
    }
    private val nameById: Map<Int, String> =
        (R.string::class.java.fields + R.plurals::class.java.fields).associate { it.getInt(null) to it.name }

    override fun get(id: Int, vararg args: Any): String {
        val text = byName.getValue(nameById.getValue(id))
        return if (args.isEmpty()) text else text.format(*args)
    }

    override fun count(id: Int, count: Int): String =
        byName.getValue("${nameById.getValue(id)}/${if (count == 1) "one" else "other"}").format(count)
}
