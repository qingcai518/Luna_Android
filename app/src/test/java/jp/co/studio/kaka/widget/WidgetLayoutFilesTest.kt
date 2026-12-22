package jp.co.studio.kaka.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** RemoteViews 只能用少数几种 View；用错了编译不报错，桌面上会显示「无法加载小组件」。 */
class WidgetLayoutFilesTest {

    private val supported = setOf("FrameLayout", "LinearLayout", "ImageView", "TextView")

    @Test
    fun `widget layouts only use views that RemoteViews can inflate`() {
        val files = File("src/main/res/layout").listFiles { file -> file.name.startsWith("widget_") }.orEmpty()
        assertTrue("找不到小组件布局", files.isNotEmpty())
        files.forEach { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("*")
            val unsupported = (0 until nodes.length).map { nodes.item(it).nodeName }.filterNot { it in supported }
            assertEquals(file.name, emptyList<String>(), unsupported)
        }
    }
}
