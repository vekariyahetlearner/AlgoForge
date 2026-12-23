package android.content.res

import java.io.FileNotFoundException
import java.io.InputStream

class AssetManager(private val classLoader: ClassLoader = Thread.currentThread().contextClassLoader) {
    fun open(fileName: String): InputStream {
        val clean = fileName.trimStart('/')
        return classLoader.getResourceAsStream(clean)
            ?: AssetManager::class.java.classLoader?.getResourceAsStream(clean)
            ?: throw FileNotFoundException("Bundled asset not found: $clean")
    }
}
