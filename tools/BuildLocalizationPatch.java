import com.google.gson.JsonParser;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.jar.JarFile;

public class BuildLocalizationPatch implements Opcodes {
    static final String OWNER = "com/moulberry/axiom/i18n/LocalizationLoader";

    public static void main(String[] args) throws Exception {
        try (JarFile jar = new JarFile(args[0])) {
            var metadata = JsonParser.parseString(new String(jar.getInputStream(jar.getJarEntry("fabric.mod.json")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if (!metadata.get("version").getAsString().equals("6.0.5")) throw new IllegalArgumentException("Axiom 6.0.5 required");
            ClassNode node = new ClassNode();
            new ClassReader(jar.getInputStream(jar.getJarEntry(OWNER + ".class")).readAllBytes()).accept(node, 0);
            boolean namedMinecraft = node.methods.stream().flatMap(m -> java.util.stream.StreamSupport.stream(m.instructions.spliterator(), false))
                .anyMatch(i -> i instanceof MethodInsnNode m && m.owner.equals("net/minecraft/client/Minecraft"));
            if (!namedMinecraft) throw new IllegalArgumentException("The MC26.1 build with named Minecraft classes is required");
            MethodNode worker = node.methods.stream().filter(m -> m.name.equals("lambda$languageChanged$0") && m.desc.equals("()V")).findFirst().orElseThrow();
            // Keep the original 6.0.5 parser and mappings, but never overwrite the bundled local translations.
            worker.instructions.clear();
            worker.tryCatchBlocks.clear();
            if (worker.localVariables != null) worker.localVariables.clear();
            worker.visibleLocalVariableAnnotations = null;
            worker.invisibleLocalVariableAnnotations = null;
            worker.instructions.add(new MethodInsnNode(INVOKESTATIC, OWNER, "applyCachedTranslations", "()V", false));
            worker.instructions.add(new FieldInsnNode(GETSTATIC, OWNER, "appliedCachedTranslations", "Z"));
            LabelNode end = new LabelNode();
            worker.instructions.add(new JumpInsnNode(IFEQ, end));
            worker.instructions.add(new InsnNode(ICONST_1));
            worker.instructions.add(new FieldInsnNode(PUTSTATIC, "com/moulberry/axiom/StaticValues", "shouldReloadResourcesForLanguage", "Z"));
            worker.instructions.add(end);
            worker.instructions.add(new FrameNode(F_SAME, 0, null, 0, null));
            worker.instructions.add(new InsnNode(RETURN));
            worker.maxStack = 1;
            worker.maxLocals = 0;
            // The private network helper is now unused. Do not retain its embedded upstream credential.
            if (!node.methods.removeIf(m -> m.name.equals("fetchUpdateCount") && m.desc.equals("()I"))) throw new IllegalStateException("Expected network helper missing");
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            Path out = Path.of(args[1]).resolve(OWNER + ".class");
            Files.createDirectories(out.getParent());
            Files.write(out, writer.toByteArray());
            System.out.println("Built local-only 6.0.5 LocalizationLoader: " + out);
        }
    }
}
