import javassist.bytecode.ClassFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * Combines a Fabric Vivid Move JAR with a fully isolated NeoForge copy.
 *
 * <p>The Fabric archive remains the primary namespace. Every Vivid Move class
 * from the NeoForge archive is relocated so loader-specific common classes can
 * coexist without either loader resolving the other platform's implementation.
 */
public final class UniversalJarMerger {
    private static final String CLASS_PREFIX = "com.vividmove";
    private static final String RELOCATED_PREFIX = "com.vividmove.universal.neoforge";

    private UniversalJarMerger() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException(
                    "Usage: UniversalJarMerger <fabric.jar> <neoforge.jar> <output.jar>");
        }
        Path fabricPath = Path.of(args[0]);
        Path neoForgePath = Path.of(args[1]);
        Path outputPath = Path.of(args[2]);
        Files.createDirectories(outputPath.toAbsolutePath().getParent());

        try (JarFile fabric = new JarFile(fabricPath.toFile());
             JarFile neoForge = new JarFile(neoForgePath.toFile())) {
            Map<String, String> relocations = collectRelocations(neoForge);
            Manifest manifest = fabric.getManifest();
            try (JarOutputStream output = manifest == null
                    ? new JarOutputStream(Files.newOutputStream(outputPath))
                    : new JarOutputStream(Files.newOutputStream(outputPath), manifest)) {
                Set<String> written = new HashSet<>();
                written.add("META-INF/MANIFEST.MF");
                copyFabric(fabric, output, written);
                copyRelocatedClasses(neoForge, output, written, relocations);
                copyNeoForgeMetadata(neoForge, output, written);
                copyNeoForgeMixin(neoForge, output, written,
                        "vivid_move.mixins.json", "vivid_move.neoforge.mixins.json");
                copyNeoForgeMixin(neoForge, output, written,
                        "vivid_move.client.mixins.json", "vivid_move.neoforge.client.mixins.json");
                copyNeoForgeMixin(neoForge, output, written,
                        "vivid_move.blood.mixins.json", "vivid_move.neoforge.blood.mixins.json");
            }
        }
    }

    private static Map<String, String> collectRelocations(JarFile neoForge) throws IOException {
        Map<String, String> relocations = new HashMap<>();
        for (JarEntry entry : entries(neoForge)) {
            if (!entry.isDirectory() && entry.getName().startsWith("com/vividmove/")
                    && entry.getName().endsWith(".class")) {
                byte[] bytes = neoForge.getInputStream(entry).readAllBytes();
                ClassFile classFile = readClass(bytes);
                String oldName = classFile.getName();
                String newName = RELOCATED_PREFIX + oldName.substring(CLASS_PREFIX.length());
                // ClassFile's map overload uses JVM-internal slash names.
                relocations.put(oldName.replace('.', '/'), newName.replace('.', '/'));
            }
        }
        return relocations;
    }

    private static void copyFabric(JarFile fabric, JarOutputStream output,
                                   Set<String> written) throws IOException {
        for (JarEntry entry : entries(fabric)) {
            String name = entry.getName();
            if ("META-INF/MANIFEST.MF".equalsIgnoreCase(name) || !written.add(name)) continue;
            write(output, name, entry.isDirectory() ? new byte[0]
                    : fabric.getInputStream(entry).readAllBytes());
        }
    }

    private static void copyRelocatedClasses(JarFile neoForge, JarOutputStream output,
                                             Set<String> written,
                                             Map<String, String> relocations) throws IOException {
        for (JarEntry entry : entries(neoForge)) {
            if (entry.isDirectory() || !entry.getName().startsWith("com/vividmove/")
                    || !entry.getName().endsWith(".class")) continue;
            ClassFile classFile = readClass(neoForge.getInputStream(entry).readAllBytes());
            classFile.renameClass(relocations);
            String name = classFile.getName().replace('.', '/') + ".class";
            if (!written.add(name)) throw new IOException("Duplicate relocated class: " + name);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream data = new DataOutputStream(bytes)) {
                classFile.write(data);
            }
            write(output, name, bytes.toByteArray());
        }
    }

    private static void copyNeoForgeMetadata(JarFile neoForge, JarOutputStream output,
                                             Set<String> written) throws IOException {
        String name = "META-INF/neoforge.mods.toml";
        JarEntry source = neoForge.getJarEntry(name);
        if (source == null) throw new IOException("NeoForge metadata is missing: " + name);
        String text = new String(neoForge.getInputStream(source).readAllBytes(), StandardCharsets.UTF_8)
                .replace("vivid_move.client.mixins.json", "vivid_move.neoforge.client.mixins.json")
                .replace("vivid_move.blood.mixins.json", "vivid_move.neoforge.blood.mixins.json")
                .replace("vivid_move.mixins.json", "vivid_move.neoforge.mixins.json");
        if (!written.add(name)) throw new IOException("Duplicate metadata: " + name);
        write(output, name, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void copyNeoForgeMixin(JarFile neoForge, JarOutputStream output,
                                          Set<String> written, String sourceName,
                                          String outputName) throws IOException {
        JarEntry source = neoForge.getJarEntry(sourceName);
        if (source == null) throw new IOException("NeoForge mixin config is missing: " + sourceName);
        String text = new String(neoForge.getInputStream(source).readAllBytes(), StandardCharsets.UTF_8)
                .replace(CLASS_PREFIX, RELOCATED_PREFIX);
        if (!written.add(outputName)) throw new IOException("Duplicate mixin config: " + outputName);
        write(output, outputName, text.getBytes(StandardCharsets.UTF_8));
    }

    private static ClassFile readClass(byte[] bytes) throws IOException {
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            return new ClassFile(input);
        }
    }

    private static List<JarEntry> entries(JarFile jar) {
        List<JarEntry> result = new ArrayList<>();
        jar.entries().asIterator().forEachRemaining(result::add);
        return result;
    }

    private static void write(JarOutputStream output, String name, byte[] bytes) throws IOException {
        JarEntry entry = new JarEntry(name);
        entry.setTime(0L);
        output.putNextEntry(entry);
        output.write(bytes);
        output.closeEntry();
    }
}
