package resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Opens game assets (map files, textures) by relative path. The classpath is
 * searched first so assets work when packaged inside a jar; the filesystem,
 * relative to the working directory, is the fallback so assets in plain project
 * folders (such as {@code maps/} and {@code textures/}) keep working during
 * development. Stateless utility with no dependencies on other game packages.
 */
public final class ResourceLoader {

    /**
     * Private constructor prevents instantiation of this stateless utility class.
     */
    private ResourceLoader() {
    }

    /**
     * Opens an asset as a stream. The caller is responsible for closing it.
     *
     * @param path asset path relative to a classpath root or the working directory
     * @return an open input stream positioned at the start of the asset
     * @throws IOException if the asset exists on neither the classpath nor the filesystem
     */
    public static InputStream open(String path) throws IOException {
        InputStream stream = ResourceLoader.class.getClassLoader().getResourceAsStream(path);
        if (stream != null) {
            return stream;
        }
        return Files.newInputStream(Path.of(path));
    }
}