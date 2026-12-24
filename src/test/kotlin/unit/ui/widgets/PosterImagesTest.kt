package com.github.korurg.unit.ui.widgets

import com.github.korurg.ui.widgets.PosterImages
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class PosterImagesTest {

    private val directory = Files.createTempDirectory("kmovie-poster-images")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun writePng(name: String): Path {
        val file = directory.resolve(name)
        ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", file.toFile())
        return file
    }

    @Test
    fun `a decoded poster is served immediately by its path and size`() {
        val file = writePng("reused.png")
        assertNull(PosterImages.cached("/reused.jpg", "w342"))

        val loaded = assertNotNull(PosterImages.load("/reused.jpg", "w342", file))
        assertSame(loaded, PosterImages.cached("/reused.jpg", "w342"))
        assertNull(PosterImages.cached("/reused.jpg", "w185"))

        // The next screen reads the decoded bitmap from memory without the file.
        Files.delete(file)
        assertSame(loaded, PosterImages.load("/reused.jpg", "w342", file))
    }

    @Test
    fun `an unreadable poster is not remembered`() {
        val missing = directory.resolve("missing.png")

        assertNull(PosterImages.load("/missing.jpg", "w342", missing))
        assertNull(PosterImages.cached("/missing.jpg", "w342"))
    }
}
