package com.project.inkling.ui.theme

import com.project.inkling.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class IconTest {
    private val singleColorIcons = listOf(
        "home", "camera", "books", "search", "pen", "eraser", "undo", "back", "forward", "down",
        "up", "close", "plus", "check", "more", "refresh", "share", "user", "flash", "image",
        "trash", "copy", "download", "calendar", "bell", "info", "swap", "bookmark", "quote",
        "clock", "document", "lock", "logout",
    )
    private val starIcons = listOf("star_filled", "star_empty", "star_half")
    private val mirroredIcons = setOf("back", "forward", "undo", "logout", "star_half")

    @Test
    fun inklingIconsExposesEveryIconOnce() {
        val ids = InklingIcons.javaClass.declaredFields
            // Compose 컴파일러가 넣는 $stable 필드는 아이콘이 아니다.
            .filter { it.type == Int::class.javaPrimitiveType && !it.name.startsWith("$") }
            .map { field ->
                field.isAccessible = true
                field.getInt(InklingIcons)
            }

        assertEquals(37, ids.size)
        assertEquals(37, ids.toSet().size)
    }

    @Test
    fun inklingIconsNamesMatchDrawableResources() {
        InklingIcons.javaClass.declaredFields
            .filter { it.type == Int::class.javaPrimitiveType && !it.name.startsWith("$") }
            .forEach { field ->
                field.isAccessible = true
                val drawableName = "ic_" + field.name.replace(Regex("(?<!^)(?=[A-Z])"), "_").lowercase()

                assertEquals(
                    field.name,
                    R.drawable::class.java.getField(drawableName).getInt(null),
                    field.getInt(InklingIcons),
                )
            }
    }

    @Test
    fun logoSizeMatchesViewport() {
        val logo = vector("logo")

        assertEquals("73dp", logo.getAttribute("android:width"))
        assertEquals("73dp", logo.getAttribute("android:height"))
    }

    @Test
    fun iconsUse24Viewport() {
        (singleColorIcons + starIcons).forEach { name ->
            val vector = vector(name)

            assertEquals(name, "24", vector.getAttribute("android:viewportWidth"))
            assertEquals(name, "24", vector.getAttribute("android:viewportHeight"))
        }
    }

    @Test
    fun onlyDirectionalIconsAreAutoMirrored() {
        (singleColorIcons + starIcons + "logo").forEach { name ->
            val mirrored = vector(name).getAttribute("android:autoMirrored") == "true"

            assertEquals(name, name in mirroredIcons, mirrored)
        }
    }

    @Test
    fun strokesFollowFigmaSpec() {
        singleColorIcons.filter { it != "quote" }.forEach { name ->
            paths(name).forEach { path ->
                val width = if (name == "more") "2.6" else "1.7"

                assertEquals(name, width, path.getAttribute("android:strokeWidth"))
                assertEquals(name, "round", path.getAttribute("android:strokeLineCap"))
                assertEquals(name, "round", path.getAttribute("android:strokeLineJoin"))
                assertEquals(name, "#151B2B", path.getAttribute("android:strokeColor"))
            }
        }
    }

    @Test
    fun filledIconsKeepFigmaColors() {
        val fills = { name: String -> paths(name).map { it.getAttribute("android:fillColor") } }

        assertEquals(listOf("#8E9BB8"), fills("quote"))
        assertEquals(listOf("#1F2A44"), fills("star_filled"))
        assertEquals(listOf("#8E9BB8"), fills("star_empty"))
        assertEquals(listOf("#8E9BB8", "#1F2A44"), fills("star_half"))
        assertEquals(listOf("#1F2A44"), fills("logo"))
    }

    @Test
    fun logoAndLauncherLayersUseEvenOddFill() {
        listOf("logo", "launcher_foreground", "launcher_monochrome").forEach { name ->
            paths(name).forEach { path ->
                assertEquals(name, "evenOdd", path.getAttribute("android:fillType"))
            }
        }
    }

    @Test
    fun launcherLogoStaysInsideAdaptiveSafeZone() {
        listOf("launcher_foreground", "launcher_monochrome").forEach { name ->
            paths(name).forEach { path ->
                // 곡선 제어점까지 지름 66 원 안에 있으면 실제 윤곽도 안에 있다.
                points(path.getAttribute("android:pathData")).forEach { (x, y) ->
                    val squaredDistance = (x - 54) * (x - 54) + (y - 54) * (y - 54)

                    assertTrue("$name $x,$y", squaredDistance <= 33f * 33f)
                }
            }
        }
    }

    private fun vector(name: String): Element = DocumentBuilderFactory.newInstance()
        .newDocumentBuilder()
        .parse(File("src/main/res/drawable/ic_$name.xml"))
        .documentElement

    private fun paths(name: String): List<Element> {
        val nodes = vector(name).getElementsByTagName("path")
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun points(pathData: String): List<Pair<Float, Float>> {
        var x = 0f
        var y = 0f
        return Regex("([MLHVCZ])([^MLHVCZ]*)").findAll(pathData).flatMap { match ->
            val (command, body) = match.destructured
            val numbers = body.split(' ', ',').filter { it.isNotBlank() }.map { it.toFloat() }
            val commandPoints = when (command) {
                "H" -> numbers.map { it to y }
                "V" -> numbers.map { x to it }
                else -> numbers.chunked(2) { (px, py) -> px to py }
            }
            commandPoints.lastOrNull()?.let { (lastX, lastY) ->
                x = lastX
                y = lastY
            }
            commandPoints
        }.toList()
    }
}
