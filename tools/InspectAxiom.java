import com.google.gson.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

public class InspectAxiom {
    public static void main(String[] args) throws Exception {
        JsonArray module = JsonParser.parseString(Files.readString(Path.of(args[1]))).getAsJsonArray();
        Set<String> targets = new HashSet<>();
        Map<String, Set<String>> matches = new LinkedHashMap<>();
        for (int i = 1; i < module.size(); i++) {
            JsonObject group = module.get(i).getAsJsonObject();
            group.getAsJsonArray("target_class").forEach(c -> targets.add(c.getAsString().replace('.', '/')));
            group.getAsJsonArray("pairs").forEach(p -> matches.put(p.getAsJsonObject().get("key").getAsString(), new TreeSet<>()));
        }
        try (JarFile jar = new JarFile(args[0])) {
            for (var entries = jar.entries(); entries.hasMoreElements();) {
                var entry = entries.nextElement();
                if (!entry.getName().startsWith("com/moulberry/axiom/") || !entry.getName().endsWith(".class")) continue;
                ClassNode node = new ClassNode();
                new ClassReader(jar.getInputStream(entry).readAllBytes()).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                for (MethodNode method : node.methods) {
                    for (AbstractInsnNode insn : method.instructions) {
                        if (insn instanceof LdcInsnNode ldc && ldc.cst instanceof String s && matches.containsKey(s)) {
                            matches.get(s).add(node.name);
                        }
                    }
                }
            }
        }
        int active = 0;
        for (var entry : matches.entrySet()) {
            if (entry.getValue().stream().anyMatch(targets::contains)) active++;
            else System.out.println(new Gson().toJson(Map.of(entry.getKey(), entry.getValue())));
        }
        System.out.println("Active literal keys: " + active + "/" + matches.size());
    }
}
